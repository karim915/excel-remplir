package com.example.grades

import com.example.config.ExportAppreciationMode
import com.example.config.TeacherSettings
import org.w3c.dom.Document
import org.w3c.dom.Element
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.StringWriter
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import javax.xml.transform.OutputKeys
import javax.xml.transform.TransformerFactory
import javax.xml.transform.dom.DOMSource
import javax.xml.transform.stream.StreamResult

data class LoadedWorkbook(
    val fileName: String,
    val sheets: List<ClassSheet>,
    val originalZipEntries: Map<String, ByteArray>? = null,
    val sheetPathByName: Map<String, String> = emptyMap()
)

object ExcelWorkbookManager {

    fun parseXlsx(fileName: String, bytes: ByteArray, settings: TeacherSettings): LoadedWorkbook {
        val entries = readZipEntries(bytes)
        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { parseSharedStrings(it) } ?: emptyList()

        val workbookXml = entries["xl/workbook.xml"]
            ?: throw IllegalArgumentException("ملف Excel غير صالح (missing workbook.xml)")
        val relsXml = entries["xl/_rels/workbook.xml.rels"]

        val relTargets = if (relsXml != null) parseWorkbookRels(relsXml) else emptyMap()
        val sheetInfos = parseWorkbookSheets(workbookXml, relTargets)

        val parsedSheets = mutableListOf<ClassSheet>()
        val sheetPaths = mutableMapOf<String, String>()

        for ((sheetName, zipPath) in sheetInfos) {
            val sheetBytes = entries[zipPath] ?: continue
            val cellMap = parseWorksheetCells(sheetBytes, sharedStrings)
            val maxRow = cellMap.keys.maxOfOrNull { it.first } ?: 0

            val r8a = cellMap[8 to 1].orEmpty()
            val r7a = cellMap[7 to 1].orEmpty()
            val banner = cellMap[5 to 1].orEmpty().ifBlank { sheetName }

            val startRow = if (r8a.contains("التعريف") || r7a.contains("matricule", ignoreCase = true) || maxRow >= 9) {
                9
            } else {
                2
            }

            val students = mutableListOf<StudentGrade>()
            for (r in startRow..maxRow) {
                val nom = cellMap[r to 2].orEmpty().trim()
                val prenom = cellMap[r to 3].orEmpty().trim()
                if (nom.isEmpty() && prenom.isEmpty()) continue

                val matricule = cellMap[r to 1].orEmpty().trim()
                val birthDate = cellMap[r to 4].orEmpty().trim()
                val eval = GradeCalculator.parseGradeInput(cellMap[r to 5])
                val devoir = GradeCalculator.parseGradeInput(cellMap[r to 6])
                val examen = GradeCalculator.parseGradeInput(cellMap[r to 7])
                val existingObs = cellMap[r to 8].orEmpty().trim()
                val avg = GradeCalculator.computeAverage(eval, devoir, examen, settings)
                val obs = existingObs.ifBlank {
                    GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text
                }

                students.add(
                    StudentGrade(
                        rowIndex = r,
                        matricule = matricule,
                        nom = nom,
                        prenom = prenom,
                        birthDate = birthDate,
                        eval = eval,
                        devoir = devoir,
                        examen = examen,
                        appreciation = obs
                    )
                )
            }

            if (students.isNotEmpty()) {
                parsedSheets.add(ClassSheet(sheetName = sheetName, banner = banner, students = students))
                sheetPaths[sheetName] = zipPath
            }
        }

        if (parsedSheets.isEmpty()) {
            throw IllegalArgumentException("لم يتم العثور على قوائم تلاميذ داخل ملف الإكسل.")
        }

        return LoadedWorkbook(
            fileName = fileName,
            sheets = parsedSheets,
            originalZipEntries = entries,
            sheetPathByName = sheetPaths
        )
    }

    fun exportXlsx(
        loadedWorkbook: LoadedWorkbook?,
        sheets: List<ClassSheet>,
        settings: TeacherSettings
    ): ByteArray {
        val existingEntries = loadedWorkbook?.originalZipEntries
        val pathMap = loadedWorkbook?.sheetPathByName.orEmpty()

        if (existingEntries != null && pathMap.isNotEmpty()) {
            val updatedEntries = existingEntries.toMutableMap()
            for (sheet in sheets) {
                val zipPath = pathMap[sheet.sheetName] ?: continue
                val originalSheetBytes = existingEntries[zipPath] ?: continue
                updatedEntries[zipPath] = updateWorksheetXml(
                    sheetBytes = originalSheetBytes,
                    students = sheet.students,
                    mode = settings.exportAppreciationMode,
                    settings = settings
                )
            }
            return writeZipEntries(updatedEntries)
        }

        return buildFreshXlsx(sheets, settings)
    }

    fun createDemoWorkbook(settings: TeacherSettings): LoadedWorkbook {
        val teacherLabel = settings.teacherName.takeIf { it.isNotBlank() }?.let { " — الأستاذ: $it" }.orEmpty()
        val banner = "وثيقة حجز النقاط — الطور: ${settings.educationLevel.labelAr} — مادة: ${settings.subject}$teacherLabel"
        val demoStudents = listOf(
            StudentGrade(9, "1001420010201500", "بكرو", "أحمد", "2014-03-25", 16.0, 13.5, 14.0),
            StudentGrade(10, "1101420010728200", "بولومة", "صفاء", "2014-10-11", 19.0, 15.0, 16.5),
            StudentGrade(11, "1101420010562000", "كوري", "رهام", "2014-08-12", 19.0, 18.5, 19.5),
            StudentGrade(12, "1001320020228400", "حمادي", "زين العابدين", "2013-04-15", 10.0, 8.0, 9.0),
            StudentGrade(13, "1001020020493700", "جرفي", "خليفة", "2010-10-03", 12.0, 5.0, 6.0)
        ).map { s ->
            val avg = GradeCalculator.computeAverage(s.eval, s.devoir, s.examen, settings)
            s.copy(appreciation = GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text)
        }

        return LoadedWorkbook(
            fileName = "نموذج_تجريبي_الفصل_الأول.xlsx",
            sheets = listOf(
                ClassSheet(
                    sheetName = "2200001",
                    banner = banner,
                    students = demoStudents
                )
            )
        )
    }

    private fun readZipEntries(bytes: ByteArray): Map<String, ByteArray> {
        val map = linkedMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zis ->
            var entry: ZipEntry? = zis.nextEntry
            while (entry != null) {
                if (!entry.isDirectory) {
                    map[entry.name] = zis.readBytes()
                }
                zis.closeEntry()
                entry = zis.nextEntry
            }
        }
        return map
    }

    private fun writeZipEntries(entries: Map<String, ByteArray>): ByteArray {
        val baos = ByteArrayOutputStream()
        ZipOutputStream(baos).use { zos ->
            for ((name, data) in entries) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(data)
                zos.closeEntry()
            }
        }
        return baos.toByteArray()
    }

    private fun parseXml(bytes: ByteArray): Document {
        val factory = DocumentBuilderFactory.newInstance().apply {
            isNamespaceAware = true
        }
        return factory.newDocumentBuilder().parse(ByteArrayInputStream(bytes))
    }

    private fun parseSharedStrings(bytes: ByteArray): List<String> {
        val doc = parseXml(bytes)
        val siList = doc.getElementsByTagName("si")
        val strings = ArrayList<String>(siList.length)
        for (i in 0 until siList.length) {
            val si = siList.item(i)
            strings.add(extractTextContent(si))
        }
        return strings
    }

    private fun extractTextContent(node: org.w3c.dom.Node): String {
        val sb = StringBuilder()
        val children = node.childNodes
        for (i in 0 until children.length) {
            val child = children.item(i)
            if (child.localName == "t" || child.nodeName == "t") {
                sb.append(child.textContent.orEmpty())
            } else if (child.hasChildNodes()) {
                sb.append(extractTextContent(child))
            }
        }
        return sb.toString()
    }

    private fun parseWorkbookRels(bytes: ByteArray): Map<String, String> {
        val doc = parseXml(bytes)
        val relNodes = doc.getElementsByTagName("Relationship")
        val map = mutableMapOf<String, String>()
        for (i in 0 until relNodes.length) {
            val el = relNodes.item(i) as? Element ?: continue
            val id = el.getAttribute("Id")
            val target = el.getAttribute("Target")
            if (id.isNotBlank() && target.isNotBlank()) {
                val cleanPath = if (target.startsWith("/")) {
                    target.removePrefix("/")
                } else if (target.startsWith("xl/")) {
                    target
                } else {
                    "xl/$target"
                }
                map[id] = cleanPath
            }
        }
        return map
    }

    private fun parseWorkbookSheets(
        bytes: ByteArray,
        relTargets: Map<String, String>
    ): List<Pair<String, String>> {
        val doc = parseXml(bytes)
        val sheetNodes = doc.getElementsByTagName("sheet")
        val list = mutableListOf<Pair<String, String>>()
        for (i in 0 until sheetNodes.length) {
            val el = sheetNodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            val rId = el.getAttributeNS(
                "http://schemas.openxmlformats.org/officeDocument/2006/relationships",
                "id"
            ).ifBlank { el.getAttribute("r:id") }
            val path = relTargets[rId] ?: "xl/worksheets/sheet${i + 1}.xml"
            if (name.isNotBlank()) {
                list.add(name to path)
            }
        }
        return list
    }

    private fun parseWorksheetCells(
        bytes: ByteArray,
        sharedStrings: List<String>
    ): Map<Pair<Int, Int>, String> {
        val doc = parseXml(bytes)
        val cells = doc.getElementsByTagName("c")
        val map = mutableMapOf<Pair<Int, Int>, String>()
        for (i in 0 until cells.length) {
            val cell = cells.item(i) as? Element ?: continue
            val ref = cell.getAttribute("r")
            val coord = parseCellRef(ref) ?: continue
            val type = cell.getAttribute("t")

            val value = when (type) {
                "s" -> {
                    val idx = findChildText(cell, "v")?.toIntOrNull()
                    if (idx != null && idx in sharedStrings.indices) sharedStrings[idx] else ""
                }
                "inlineStr" -> {
                    val isNode = findChildElement(cell, "is")
                    if (isNode != null) extractTextContent(isNode) else ""
                }
                else -> {
                    findChildText(cell, "v") ?: ""
                }
            }
            map[coord] = value
        }
        return map
    }

    private fun updateWorksheetXml(
        sheetBytes: ByteArray,
        students: List<StudentGrade>,
        mode: ExportAppreciationMode,
        settings: TeacherSettings
    ): ByteArray {
        val doc = parseXml(sheetBytes)
        val ns = doc.documentElement.namespaceURI
        val sheetData = findChildElement(doc.documentElement, "sheetData")
            ?: return sheetBytes

        val rowElements = mutableMapOf<Int, Element>()
        val children = sheetData.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if (el.localName == "row" || el.nodeName == "row") {
                val rNum = el.getAttribute("r").toIntOrNull()
                if (rNum != null) rowElements[rNum] = el
            }
        }

        for (student in students) {
            val r = student.rowIndex
            val rowEl = rowElements[r] ?: doc.createElementNS(ns, "row").apply {
                setAttribute("r", r.toString())
                sheetData.appendChild(this)
                rowElements[r] = this
            }

            setNumericCell(doc, ns, rowEl, "E$r", student.eval)
            setNumericCell(doc, ns, rowEl, "F$r", student.devoir)
            setNumericCell(doc, ns, rowEl, "G$r", student.examen)

            val avg = GradeCalculator.computeAverage(student.eval, student.devoir, student.examen, settings)
            val obsText = student.appreciation.ifBlank {
                GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text
            }

            if (mode == ExportAppreciationMode.FORMULA) {
                val formula = buildAppreciationFormula(r)
                setFormulaStringCell(doc, ns, rowEl, "H$r", formula, obsText)
            } else {
                setInlineStringCell(doc, ns, rowEl, "H$r", obsText)
            }
        }

        val transformer = TransformerFactory.newInstance().newTransformer().apply {
            setOutputProperty(OutputKeys.ENCODING, "UTF-8")
            setOutputProperty(OutputKeys.OMIT_XML_DECLARATION, "no")
        }
        val writer = StringWriter()
        transformer.transform(DOMSource(doc), StreamResult(writer))
        return writer.toString().toByteArray(Charsets.UTF_8)
    }

    private fun buildAppreciationFormula(r: Int): String {
        val m = "((E$r+F$r)/2+2*G$r)/3"
        return "IF(OR(E$r=\"\",F$r=\"\",G$r=\"\"),\"\",IF($m>=18,\"نتائج ممتازة\",IF($m>=16,\"نتائج جيدة جدا\",IF($m>=14,\"نتائج جيدة\",IF($m>=12,\"نتائج حسنة\",IF($m>=10,\"نتائج مقبولة\",IF($m>=7,\"دون المتوسط\",\"نتائج ضعيفة\")))))))"
    }

    private fun findOrCreateCell(doc: Document, ns: String?, rowEl: Element, cellRef: String): Element {
        val children = rowEl.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if ((el.localName == "c" || el.nodeName == "c") && el.getAttribute("r") == cellRef) {
                return el
            }
        }
        return doc.createElementNS(ns, "c").apply {
            setAttribute("r", cellRef)
            rowEl.appendChild(this)
        }
    }

    private fun clearCellChildren(cell: Element) {
        while (cell.hasChildNodes()) {
            cell.removeChild(cell.firstChild)
        }
    }

    private fun setNumericCell(doc: Document, ns: String?, rowEl: Element, ref: String, value: Double?) {
        val cell = findOrCreateCell(doc, ns, rowEl, ref)
        clearCellChildren(cell)
        cell.removeAttribute("t")
        if (value != null) {
            val vEl = doc.createElementNS(ns, "v").apply {
                textContent = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
            }
            cell.appendChild(vEl)
        }
    }

    private fun setInlineStringCell(doc: Document, ns: String?, rowEl: Element, ref: String, text: String) {
        val cell = findOrCreateCell(doc, ns, rowEl, ref)
        clearCellChildren(cell)
        if (text.isBlank()) {
            cell.removeAttribute("t")
            return
        }
        cell.setAttribute("t", "inlineStr")
        val isEl = doc.createElementNS(ns, "is")
        val tEl = doc.createElementNS(ns, "t").apply { textContent = text }
        isEl.appendChild(tEl)
        cell.appendChild(isEl)
    }

    private fun setFormulaStringCell(
        doc: Document,
        ns: String?,
        rowEl: Element,
        ref: String,
        formula: String,
        cachedResult: String
    ) {
        val cell = findOrCreateCell(doc, ns, rowEl, ref)
        clearCellChildren(cell)
        cell.setAttribute("t", "str")
        val fEl = doc.createElementNS(ns, "f").apply { textContent = formula }
        val vEl = doc.createElementNS(ns, "v").apply { textContent = cachedResult }
        cell.appendChild(fEl)
        cell.appendChild(vEl)
    }

    private fun buildFreshXlsx(sheets: List<ClassSheet>, settings: TeacherSettings): ByteArray {
        val entries = linkedMapOf<String, ByteArray>()

        val contentTypes = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">""")
            append("""<Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>""")
            append("""<Default Extension="xml" ContentType="application/xml"/>""")
            append("""<Override PartName="/xl/workbook.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml"/>""")
            append("""<Override PartName="/xl/styles.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml"/>""")
            sheets.forEachIndexed { idx, _ ->
                append("""<Override PartName="/xl/worksheets/sheet${idx + 1}.xml" ContentType="application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml"/>""")
            }
            append("""</Types>""")
        }
        entries["[Content_Types].xml"] = contentTypes.toByteArray(Charsets.UTF_8)

        entries["_rels/.rels"] = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
<Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="xl/workbook.xml"/>
</Relationships>""".toByteArray(Charsets.UTF_8)

        val workbookXml = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<workbook xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main" xmlns:r="http://schemas.openxmlformats.org/officeDocument/2006/relationships">""")
            append("""<sheets>""")
            sheets.forEachIndexed { idx, sheet ->
                val escapedName = escapeXml(sheet.sheetName)
                append("""<sheet name="$escapedName" sheetId="${idx + 1}" r:id="rId${idx + 1}"/>""")
            }
            append("""</sheets></workbook>""")
        }
        entries["xl/workbook.xml"] = workbookXml.toByteArray(Charsets.UTF_8)

        val wbRels = buildString {
            append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
            append("""<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">""")
            sheets.forEachIndexed { idx, _ ->
                append("""<Relationship Id="rId${idx + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet" Target="worksheets/sheet${idx + 1}.xml"/>""")
            }
            append("""<Relationship Id="rId${sheets.size + 1}" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles" Target="styles.xml"/>""")
            append("""</Relationships>""")
        }
        entries["xl/_rels/workbook.xml.rels"] = wbRels.toByteArray(Charsets.UTF_8)

        entries["xl/styles.xml"] = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<styleSheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">
<fonts count="2">
<font><sz val="11"/><name val="Arial"/></font>
<font><b/><sz val="11"/><name val="Arial"/></font>
</fonts>
<fills count="2"><fill><patternFill patternType="none"/></fill><fill><patternFill patternType="gray125"/></fill></fills>
<borders count="1"><border><left/><right/><top/><bottom/><diagonal/></border></borders>
<cellStyleXfs count="1"><xf numFmtId="0" fontId="0" fillId="0" borderId="0"/></cellStyleXfs>
<cellXfs count="2">
<xf numFmtId="0" fontId="0" fillId="0" borderId="0" xfId="0"/>
<xf numFmtId="0" fontId="1" fillId="0" borderId="0" xfId="0" applyFont="1"/>
</cellXfs>
</styleSheet>""".toByteArray(Charsets.UTF_8)

        sheets.forEachIndexed { idx, sheet ->
            val sheetXml = buildFreshSheetXml(sheet, settings)
            entries["xl/worksheets/sheet${idx + 1}.xml"] = sheetXml.toByteArray(Charsets.UTF_8)
        }

        return writeZipEntries(entries)
    }

    private fun buildFreshSheetXml(sheet: ClassSheet, settings: TeacherSettings): String {
        val sb = StringBuilder()
        sb.append("""<?xml version="1.0" encoding="UTF-8" standalone="yes"?>""")
        sb.append("""<worksheet xmlns="http://schemas.openxmlformats.org/spreadsheetml/2006/main">""")
        sb.append("""<sheetViews><sheetView rightToLeft="1" workbookViewId="0"/></sheetViews>""")
        sb.append("""<cols>""")
        sb.append("""<col min="1" max="1" width="18" customWidth="1"/>""")
        sb.append("""<col min="2" max="3" width="18" customWidth="1"/>""")
        sb.append("""<col min="4" max="4" width="14" customWidth="1"/>""")
        sb.append("""<col min="5" max="7" width="14" customWidth="1"/>""")
        sb.append("""<col min="8" max="8" width="22" customWidth="1"/>""")
        sb.append("""</cols>""")
        sb.append("""<sheetData>""")

        // Row 5 banner
        sb.append("""<row r="5">""")
        sb.append(inlineCell("A5", sheet.banner, styleIndex = 1))
        sb.append("""</row>""")

        // Row 8 headers
        val headers = listOf(
            "A8" to "رقم التعريف",
            "B8" to "اللقب",
            "C8" to "الاسم",
            "D8" to "تاريخ الميلاد",
            "E8" to "معدل تقويم النشاطات /20",
            "F8" to "الفرض /20",
            "G8" to "الإختبار /20",
            "H8" to "التقديرات"
        )
        sb.append("""<row r="8">""")
        for ((ref, title) in headers) {
            sb.append(inlineCell(ref, title, styleIndex = 1))
        }
        sb.append("""</row>""")

        // Student rows
        for (st in sheet.students) {
            val r = st.rowIndex
            sb.append("""<row r="$r">""")
            sb.append(inlineCell("A$r", st.matricule))
            sb.append(inlineCell("B$r", st.nom))
            sb.append(inlineCell("C$r", st.prenom))
            sb.append(inlineCell("D$r", st.birthDate))
            if (st.eval != null) sb.append(numericCell("E$r", st.eval))
            if (st.devoir != null) sb.append(numericCell("F$r", st.devoir))
            if (st.examen != null) sb.append(numericCell("G$r", st.examen))

            val avg = GradeCalculator.computeAverage(st.eval, st.devoir, st.examen, settings)
            val obs = st.appreciation.ifBlank {
                GradeCalculator.getAppreciation(avg, settings.interfaceLanguage).text
            }
            if (settings.exportAppreciationMode == ExportAppreciationMode.FORMULA) {
                val formula = escapeXml(buildAppreciationFormula(r))
                sb.append("""<c r="H$r" t="str"><f>$formula</f><v>${escapeXml(obs)}</v></c>""")
            } else if (obs.isNotBlank()) {
                sb.append(inlineCell("H$r", obs))
            }
            sb.append("""</row>""")
        }

        sb.append("""</sheetData></worksheet>""")
        return sb.toString()
    }

    private fun inlineCell(ref: String, value: String, styleIndex: Int = 0): String {
        val styleAttr = if (styleIndex > 0) """ s="$styleIndex"""" else ""
        return """<c r="$ref"$styleAttr t="inlineStr"><is><t>${escapeXml(value)}</t></is></c>"""
    }

    private fun numericCell(ref: String, value: Double): String {
        val formatted = if (value % 1.0 == 0.0) value.toInt().toString() else value.toString()
        return """<c r="$ref"><v>$formatted</v></c>"""
    }

    private fun escapeXml(input: String): String = input
        .replace("&", "&amp;")
        .replace("<", "&lt;")
        .replace(">", "&gt;")
        .replace("\"", "&quot;")
        .replace("'", "&apos;")

    private fun parseCellRef(ref: String): Pair<Int, Int>? {
        if (ref.isBlank()) return null
        var col = 0
        var idx = 0
        while (idx < ref.length && ref[idx].isLetter()) {
            col = col * 26 + (ref[idx].uppercaseChar() - 'A' + 1)
            idx++
        }
        val row = ref.substring(idx).toIntOrNull() ?: return null
        if (col <= 0) return null
        return row to col
    }

    private fun findChildElement(parent: Element, localName: String): Element? {
        val children = parent.childNodes
        for (i in 0 until children.length) {
            val el = children.item(i) as? Element ?: continue
            if (el.localName == localName || el.nodeName == localName) return el
        }
        return null
    }

    private fun findChildText(parent: Element, localName: String): String? =
        findChildElement(parent, localName)?.textContent
}
