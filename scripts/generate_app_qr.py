#!/usr/bin/env python3
"""
Generate a high-contrast, easily scannable QR Code (PNG or SVG)
for a direct HTTPS Android (.apk) download link or landing page.

Dependencies:
    pip install "qrcode[pil]"
Optional (for proper Arabic text shaping in Pillow PNGs):
    pip install arabic-reshaper python-bidi

Example:
    python scripts/generate_app_qr.py \
        --url "https://example.com/releases/TeacherAssistant-v1.0.apk" \
        --app-name "مساعد الأستاذ" \
        --version "v1.0" \
        --subtitle "امسح الرمز لتحميل ملف APK" \
        --output "teacher_assistant_apk_qr.png"
"""

from __future__ import annotations

import argparse
import base64
import mimetypes
import sys
import xml.etree.ElementTree as ET
from pathlib import Path
from urllib.parse import urlparse

import qrcode
import qrcode.constants
import qrcode.image.svg
from PIL import Image, ImageDraw, ImageFont


ERROR_CORRECTION_LEVELS = {
    "M": qrcode.constants.ERROR_CORRECT_M,
    "H": qrcode.constants.ERROR_CORRECT_H,
}


def validate_apk_https_url(raw_url: str, require_https: bool = True) -> str:
    """Validate that the download URL is non-empty, valid, and uses HTTPS."""
    url = raw_url.strip()
    if not url:
        raise ValueError("رابط التحميل لا يمكن أن يكون فارغاً.")

    if "[" in url or "]" in url:
        raise ValueError("يرجى استبدال النص التوضيحي برابط HTTPS حقيقي لملف APK.")

    parsed = urlparse(url)
    allowed = ("https",) if require_https else ("http", "https")
    if parsed.scheme.lower() not in allowed:
        raise ValueError("يجب أن يبدأ الرابط ببروتوكول https:// لضمان أمان وموثوقية التحميل.")
    if not parsed.netloc or "." not in parsed.netloc:
        raise ValueError("الرابط لا يحتوي على اسم نطاق (Domain) صالح.")

    return url


def _shape_text_for_pillow(text: str) -> str:
    """Shape Arabic text for Pillow if arabic_reshaper & python-bidi are installed."""
    has_arabic = any("\u0600" <= ch <= "\u06FF" for ch in text)
    if not has_arabic:
        return text
    try:
        import arabic_reshaper
        from bidi.algorithm import get_display

        return get_display(arabic_reshaper.reshape(text))
    except ImportError:
        return text


def _load_font(size: int, font_path: str | None = None) -> ImageFont.ImageFont | ImageFont.FreeTypeFont:
    repo_cairo = Path(__file__).resolve().parent.parent / "app/src/main/res/font/cairo.ttf"
    candidates = [
        font_path,
        str(repo_cairo),
        "/usr/share/fonts/truetype/dejavu/DejaVuSans-Bold.ttf",
        "/System/Library/Fonts/Supplemental/Arial Bold.ttf",
        "C:/Windows/Fonts/arialbd.ttf",
    ]
    for path in candidates:
        if path and Path(path).is_file():
            try:
                return ImageFont.truetype(path, size=size)
            except OSError:
                continue
    try:
        return ImageFont.load_default(size=size)
    except TypeError:
        return ImageFont.load_default()


def _embed_center_icon(qr_img: Image.Image, icon_path: Path) -> Image.Image:
    """Overlay a small centered icon with a generous white safety plate (safe under Level H)."""
    if not icon_path.is_file():
        raise FileNotFoundError(f"ملف الأيقونة غير موجود: {icon_path}")

    qr_rgba = qr_img.convert("RGBA")
    qr_w, _ = qr_rgba.size

    max_icon_size = int(qr_w * 0.17)
    pad = max(8, int(max_icon_size * 0.18))
    plate_size = max_icon_size + pad * 2
    radius = max(8, int(plate_size * 0.22))

    plate = Image.new("RGBA", (plate_size, plate_size), (0, 0, 0, 0))
    draw = ImageDraw.Draw(plate)
    draw.rounded_rectangle(
        [(0, 0), (plate_size - 1, plate_size - 1)],
        radius=radius,
        fill=(255, 255, 255, 255),
    )

    icon = Image.open(icon_path).convert("RGBA")
    icon.thumbnail((max_icon_size, max_icon_size), Image.Resampling.LANCZOS)

    plate_pos = ((qr_w - plate_size) // 2, (qr_w - plate_size) // 2)
    icon_pos = ((qr_w - icon.width) // 2, (qr_w - icon.height) // 2)

    qr_rgba.alpha_composite(plate, dest=plate_pos)
    qr_rgba.alpha_composite(icon, dest=icon_pos)
    return qr_rgba.convert("RGB")


def _compose_png_poster(
    qr_img: Image.Image,
    app_name: str | None,
    version: str | None,
    subtitle: str | None,
    font_path: str | None = None,
) -> Image.Image:
    """Add crisp title + version above/below and scan prompt below on pure white background."""
    title_text = " ".join(part for part in [app_name, version] if part and part.strip()).strip()
    sub_text = (subtitle or "").strip()
    if not title_text and not sub_text:
        return qr_img

    qr_w, qr_h = qr_img.size
    title_font = _load_font(max(22, int(qr_w * 0.062)), font_path)
    sub_font = _load_font(max(16, int(qr_w * 0.044)), font_path)
    probe = ImageDraw.Draw(qr_img)

    top_pad = 0
    shaped_title = _shape_text_for_pillow(title_text) if title_text else ""
    title_bbox = (0, 0, 0, 0)
    if shaped_title:
        title_bbox = probe.textbbox((0, 0), shaped_title, font=title_font)
        top_pad = (title_bbox[3] - title_bbox[1]) + max(28, int(qr_w * 0.06))

    bottom_pad = 0
    shaped_sub = _shape_text_for_pillow(sub_text) if sub_text else ""
    sub_bbox = (0, 0, 0, 0)
    if shaped_sub:
        sub_bbox = probe.textbbox((0, 0), shaped_sub, font=sub_font)
        bottom_pad = (sub_bbox[3] - sub_bbox[1]) + max(28, int(qr_w * 0.06))

    canvas = Image.new("RGB", (qr_w, top_pad + qr_h + bottom_pad), (255, 255, 255))
    canvas.paste(qr_img, (0, top_pad))
    draw = ImageDraw.Draw(canvas)

    if shaped_title:
        tw = title_bbox[2] - title_bbox[0]
        tx = max(8, (qr_w - tw) // 2)
        ty = max(14, (top_pad - (title_bbox[3] - title_bbox[1])) // 2) - title_bbox[1]
        draw.text((tx, ty), shaped_title, fill=(14, 77, 95), font=title_font)

    if shaped_sub:
        sw = sub_bbox[2] - sub_bbox[0]
        sx = max(8, (qr_w - sw) // 2)
        sy = top_pad + qr_h + max(6, (bottom_pad - (sub_bbox[3] - sub_bbox[1])) // 3) - sub_bbox[1]
        draw.text((sx, sy), shaped_sub, fill=(15, 23, 42), font=sub_font)

    return canvas


def generate_apk_qr_png(
    url: str,
    output_path: Path,
    app_name: str | None = None,
    version: str | None = None,
    subtitle: str | None = "امسح الرمز لتحميل ملف APK",
    icon_path: Path | None = None,
    error_correction: str = "H",
    box_size: int = 14,
    border: int = 6,
    font_path: str | None = None,
) -> Path:
    ec_key = "H" if icon_path is not None else error_correction.upper()
    qr = qrcode.QRCode(
        version=None,
        error_correction=ERROR_CORRECTION_LEVELS[ec_key],
        box_size=box_size,
        border=max(4, border),
    )
    qr.add_data(url)
    qr.make(fit=True)

    img = qr.make_image(fill_color="#000000", back_color="#FFFFFF").convert("RGB")
    if icon_path is not None:
        img = _embed_center_icon(img, icon_path)
    img = _compose_png_poster(img, app_name, version, subtitle, font_path)

    output_path.parent.mkdir(parents=True, exist_ok=True)
    img.save(output_path, format="PNG", optimize=True)
    return output_path


def generate_apk_qr_svg(
    url: str,
    output_path: Path,
    app_name: str | None = None,
    version: str | None = None,
    subtitle: str | None = "امسح الرمز لتحميل ملف APK",
    icon_path: Path | None = None,
    error_correction: str = "H",
    box_size: int = 10,
    border: int = 6,
) -> Path:
    ec_key = "H" if icon_path is not None else error_correction.upper()
    qr = qrcode.QRCode(
        version=None,
        error_correction=ERROR_CORRECTION_LEVELS[ec_key],
        box_size=box_size,
        border=max(4, border),
        image_factory=qrcode.image.svg.SvgPathImage,
    )
    qr.add_data(url)
    qr.make(fit=True)

    raw_svg = qr.make_image().to_string().decode("utf-8")
    ET.register_namespace("", "http://www.w3.org/2000/svg")
    root = ET.fromstring(raw_svg)

    width_mm = float(root.attrib.get("width", "100").replace("mm", ""))
    height_mm = float(root.attrib.get("height", "100").replace("mm", ""))
    view_box = root.attrib.get("viewBox", f"0 0 {width_mm} {height_mm}").split()
    vb_w = float(view_box[2])
    vb_h = float(view_box[3])

    title_text = " ".join(part for part in [app_name, version] if part and part.strip()).strip()
    sub_text = (subtitle or "").strip()
    extra_units = vb_h * (0.12 if title_text else 0.0) + vb_h * (0.10 if sub_text else 0.0)

    total_vb_h = vb_h + extra_units
    if extra_units > 0:
        root.attrib["height"] = f"{height_mm * (total_vb_h / vb_h):.2f}mm"
        root.attrib["viewBox"] = f"0 0 {vb_w} {total_vb_h}"

    bg = ET.Element(
        "{http://www.w3.org/2000/svg}rect",
        {"x": "0", "y": "0", "width": str(vb_w), "height": str(total_vb_h), "fill": "#FFFFFF"},
    )
    root.insert(0, bg)

    if icon_path is not None:
        if not icon_path.is_file():
            raise FileNotFoundError(f"ملف الأيقونة غير موجود: {icon_path}")
        mime, _ = mimetypes.guess_type(icon_path.name)
        mime = mime or "image/png"
        b64 = base64.b64encode(icon_path.read_bytes()).decode("ascii")

        icon_size = vb_w * 0.17
        pad = icon_size * 0.18
        plate_size = icon_size + pad * 2

        root.append(
            ET.Element(
                "{http://www.w3.org/2000/svg}rect",
                {
                    "x": f"{(vb_w - plate_size) / 2:.2f}",
                    "y": f"{(vb_h - plate_size) / 2:.2f}",
                    "width": f"{plate_size:.2f}",
                    "height": f"{plate_size:.2f}",
                    "rx": f"{plate_size * 0.22:.2f}",
                    "fill": "#FFFFFF",
                },
            )
        )
        root.append(
            ET.Element(
                "{http://www.w3.org/2000/svg}image",
                {
                    "x": f"{(vb_w - icon_size) / 2:.2f}",
                    "y": f"{(vb_h - icon_size) / 2:.2f}",
                    "width": f"{icon_size:.2f}",
                    "height": f"{icon_size:.2f}",
                    "href": f"data:{mime};base64,{b64}",
                },
            )
        )

    cursor_y = vb_h
    if title_text:
        cursor_y += vb_h * 0.08
        t_el = ET.Element(
            "{http://www.w3.org/2000/svg}text",
            {
                "x": f"{vb_w / 2:.2f}",
                "y": f"{cursor_y:.2f}",
                "text-anchor": "middle",
                "font-family": "Cairo, Arial, sans-serif",
                "font-weight": "bold",
                "font-size": f"{vb_w * 0.055:.2f}",
                "fill": "#0E4D5F",
            },
        )
        t_el.text = title_text
        root.append(t_el)

    if sub_text:
        cursor_y += vb_h * 0.085
        s_el = ET.Element(
            "{http://www.w3.org/2000/svg}text",
            {
                "x": f"{vb_w / 2:.2f}",
                "y": f"{cursor_y:.2f}",
                "text-anchor": "middle",
                "font-family": "Cairo, Arial, sans-serif",
                "font-size": f"{vb_w * 0.04:.2f}",
                "fill": "#0F172A",
            },
        )
        s_el.text = sub_text
        root.append(s_el)

    output_path.parent.mkdir(parents=True, exist_ok=True)
    ET.ElementTree(root).write(output_path, encoding="utf-8", xml_declaration=True)
    return output_path


def parse_args() -> argparse.Namespace:
    parser = argparse.ArgumentParser(
        description="Generate a crisp PNG/SVG QR Code for an HTTPS Android APK download link."
    )
    parser.add_argument("--url", required=True, help="Direct HTTPS .apk or download page URL")
    parser.add_argument("--app-name", default=None, help="App name label")
    parser.add_argument("--version", default=None, help="Optional version tag (e.g., v1.0)")
    parser.add_argument(
        "--subtitle",
        default="امسح الرمز لتحميل ملف APK",
        help="Short scan instruction beneath the QR code",
    )
    parser.add_argument("--icon", default=None, help="Optional centered branding icon path")
    parser.add_argument("--output", default="apk_download_qr.png", help="Output .png or .svg path")
    parser.add_argument("--ec", choices=["M", "H"], default="H", help="Error correction (M or H)")
    parser.add_argument("--border", type=int, default=6, help="Quiet zone width in modules (>= 4)")
    parser.add_argument("--box-size", type=int, default=14, help="PNG module pixel size")
    parser.add_argument("--font", default=None, help="Optional TTF font path")
    return parser.parse_args()


def main() -> int:
    args = parse_args()
    try:
        valid_url = validate_apk_https_url(args.url, require_https=True)
        out_path = Path(args.output)
        icon_path = Path(args.icon) if args.icon else None

        if out_path.suffix.lower() == ".svg":
            saved = generate_apk_qr_svg(
                url=valid_url,
                output_path=out_path,
                app_name=args.app_name,
                version=args.version,
                subtitle=args.subtitle,
                icon_path=icon_path,
                error_correction=args.ec,
                border=args.border,
            )
        else:
            saved = generate_apk_qr_png(
                url=valid_url,
                output_path=out_path,
                app_name=args.app_name,
                version=args.version,
                subtitle=args.subtitle,
                icon_path=icon_path,
                error_correction=args.ec,
                box_size=args.box_size,
                border=args.border,
                font_path=args.font,
            )

        print(f"QR Code generated successfully: {saved.resolve()}")
        return 0
    except Exception as exc:
        print(f"Error: {exc}", file=sys.stderr)
        return 1


if __name__ == "__main__":
    raise SystemExit(main())
