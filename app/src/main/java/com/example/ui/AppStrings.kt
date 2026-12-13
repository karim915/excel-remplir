package com.example.ui

import com.example.config.InterfaceLanguage

object AppStrings {
    fun appTitle(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "مساعد الأستاذ للرقمنة"
        InterfaceLanguage.FR -> "Assistant Enseignant"
        InterfaceLanguage.EN -> "Teacher Assistant"
    }

    fun navGrades(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "النقاط"
        InterfaceLanguage.FR -> "Notes"
        InterfaceLanguage.EN -> "Grades"
    }

    fun navScanner(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "المسح الذكي"
        InterfaceLanguage.FR -> "Scan IA"
        InterfaceLanguage.EN -> "AI Scan"
    }

    fun navFolders(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "المجلدات"
        InterfaceLanguage.FR -> "Dossiers"
        InterfaceLanguage.EN -> "Folders"
    }

    fun navSettings(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "الإعدادات"
        InterfaceLanguage.FR -> "Paramètres"
        InterfaceLanguage.EN -> "Settings"
    }

    fun wizardTitle(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "مرحباً بك أستاذنا الفاضل"
        InterfaceLanguage.FR -> "Bienvenue cher enseignant"
        InterfaceLanguage.EN -> "Welcome Teacher"
    }

    fun wizardSubtitle(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "لنقم بتهيئة مساحة عملك في 3 خطوات بسيطة دون الحاجة لأي خبرة تقنية."
        InterfaceLanguage.FR -> "Configurons votre espace de travail en 3 étapes simples."
        InterfaceLanguage.EN -> "Let's set up your workspace in 3 simple steps."
    }

    fun wizardStepProfile(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "1. معلومات الأستاذ والمادة"
        InterfaceLanguage.FR -> "1. Profil et matière"
        InterfaceLanguage.EN -> "1. Teacher Profile"
    }

    fun wizardStepFolders(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "2. اختيار مجلدات العمل"
        InterfaceLanguage.FR -> "2. Dossiers de travail"
        InterfaceLanguage.EN -> "2. Work Folders"
    }

    fun wizardStepPrefs(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "3. تفضيلات الحفظ والرقمنة"
        InterfaceLanguage.FR -> "3. Préférences d'export"
        InterfaceLanguage.EN -> "3. Save Preferences"
    }

    fun next(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "التالي"
        InterfaceLanguage.FR -> "Suivant"
        InterfaceLanguage.EN -> "Next"
    }

    fun back(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "السابق"
        InterfaceLanguage.FR -> "Retour"
        InterfaceLanguage.EN -> "Back"
    }

    fun finishSetup(lang: InterfaceLanguage) = when (lang) {
        InterfaceLanguage.AR -> "حفظ وبدء الاستخدام"
        InterfaceLanguage.FR -> "Terminer et démarrer"
        InterfaceLanguage.EN -> "Save & Start"
    }
}
