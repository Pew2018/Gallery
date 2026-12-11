#!/usr/bin/env python3
"""Regenerate every values-*/strings.xml from translations.tsv.

Run from the repository root:

    python3 tools/i18n/build.py

`translations.tsv` is the single source of truth for user-visible copy: one row
per string, one column per language. Simplified Chinese is the base; every other
language must keep the same keys and the same format specifiers. The unit test
`StringResourceCoverageTest` enforces both, so a hand edit that drops a key or a
`%1$d` fails CI instead of silently falling back to Chinese.
"""
import sys
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
RES = ROOT / "next/src/main/res"
TSV = Path(__file__).with_name("translations.tsv")

FOLDER = {
    "zh": "values",
    "en": "values-en",
    "zhTW": "values-zh-rTW",
    "vi": "values-vi",
    "ru": "values-ru",
    "fa": "values-fa",
    "ar": "values-ar",
    "az": "values-az",
    "bn": "values-bn",
    "bqi": "values-bqi-rIR",
}

# Quantity forms Android needs on top of "other". Languages whose noun does not
# change after a numeral (zh, vi, fa, az, bn, bqi) only ship "other".
PLURAL_FORMS = {
    "folders_count": {
        "en": {"one": "%1$d album"},
        "ru": {"one": "%1$d альбом", "few": "%1$d альбома", "many": "%1$d альбомов"},
        "ar": {
            "zero": "لا ألبومات",
            "one": "ألبوم واحد",
            "two": "ألبومان",
            "few": "%1$d ألبومات",
            "many": "%1$d ألبومًا",
        },
    },
    "selection_header_media": {
        "en": {"one": "%1$d item selected", "other": "%1$d items selected"},
        "ru": {
            "one": "Выбран %1$d элемент",
            "few": "Выбрано %1$d элемента",
            "many": "Выбрано %1$d элементов",
        },
        "ar": {
            "zero": "لم يُحدَّد شيء",
            "one": "محدَّد واحد",
            "two": "محدَّدان",
            "few": "%1$d محدَّدة",
            "many": "%1$d محدَّدًا",
        },
    },
    "selection_header_folders": {
        "en": {"one": "%1$d folder selected", "other": "%1$d folders selected"},
        "ru": {
            "one": "Выбрана %1$d папка",
            "few": "Выбрано %1$d папки",
            "many": "Выбрано %1$d папок",
        },
        "ar": {
            "zero": "لم يُحدَّد مجلد",
            "one": "مجلد واحد محدَّد",
            "two": "مجلدان محدَّدان",
            "few": "%1$d مجلدات محدَّدة",
            "many": "%1$d مجلدًا محدَّدًا",
        },
    },
    "album_prop_count": {
        "en": {"one": "%1$d item"},
        "ru": {"one": "%1$d элемент", "few": "%1$d элемента", "many": "%1$d элементов"},
        "ar": {
            "zero": "لا عناصر",
            "one": "عنصر واحد",
            "two": "عنصران",
            "few": "%1$d عناصر",
            "many": "%1$d عنصرًا",
        },
    },
    "photo_source_count": {
        "en": {"one": "%1$d source"},
        "ru": {"one": "%1$d источник", "few": "%1$d источника", "many": "%1$d источников"},
        "ar": {
            "zero": "لا مصادر",
            "one": "مصدر واحد",
            "two": "مصدران",
            "few": "%1$d مصادر",
            "many": "%1$d مصدرًا",
        },
    },
    "action_delete_confirm_message": {
        "en": {"one": "1 item will move to the recycle bin."},
        "ru": {
            "one": "1 элемент переместится в корзину.",
            "few": "%1$d элемента переместятся в корзину.",
            "many": "%1$d элементов переместятся в корзину.",
        },
        "ar": {
            "zero": "لن يُنقل أي عنصر إلى سلة المحذوفات.",
            "one": "سينتقل عنصر واحد إلى سلة المحذوفات.",
            "two": "سينتقل عنصران إلى سلة المحذوفات.",
            "few": "ستنتقل %1$d عناصر إلى سلة المحذوفات.",
            "many": "سينتقل %1$d عنصرًا إلى سلة المحذوفات.",
        },
    },
    "action_delete_permanent_message": {
        "en": {"one": "1 item will be deleted permanently."},
        "ru": {
            "one": "1 элемент будет удалён навсегда.",
            "few": "%1$d элемента будут удалены навсегда.",
            "many": "%1$d элементов будут удалены навсегда.",
        },
        "ar": {
            "zero": "لن يُحذف أي عنصر.",
            "one": "سيُحذف عنصر واحد نهائيًا.",
            "two": "سيُحذف عنصران نهائيًا.",
            "few": "ستُحذف %1$d عناصر نهائيًا.",
            "many": "سيُحذف %1$d عنصرًا نهائيًا.",
        },
    },
    "action_delete_permanent_warning": {
        "en": {"one": "1 item will be deleted permanently. This can't be undone."},
        "ru": {
            "one": "1 элемент будет удалён навсегда. Отменить нельзя.",
            "few": "%1$d элемента будут удалены навсегда. Отменить нельзя.",
            "many": "%1$d элементов будут удалены навсегда. Отменить нельзя.",
        },
        "ar": {
            "zero": "لن يُحذف أي عنصر.",
            "one": "سيُحذف عنصر واحد نهائيًا. لا يمكن التراجع.",
            "two": "سيُحذف عنصران نهائيًا. لا يمكن التراجع.",
            "few": "ستُحذف %1$d عناصر نهائيًا. لا يمكن التراجع.",
            "many": "سيُحذف %1$d عنصرًا نهائيًا. لا يمكن التراجع.",
        },
    },
    "security_unlock_locked": {
        "en": {"one": "Too many attempts. Try again in 1 second."},
        "ru": {
            "one": "Слишком много попыток. Повторите через 1 секунду.",
            "few": "Слишком много попыток. Повторите через %1$d секунды.",
            "many": "Слишком много попыток. Повторите через %1$d секунд.",
        },
        "ar": {
            "zero": "محاولات كثيرة. أعد المحاولة الآن.",
            "one": "محاولات كثيرة. أعد المحاولة بعد ثانية واحدة.",
            "two": "محاولات كثيرة. أعد المحاولة بعد ثانيتين.",
            "few": "محاولات كثيرة. أعد المحاولة بعد %1$d ثوانٍ.",
            "many": "محاولات كثيرة. أعد المحاولة بعد %1$d ثانية.",
        },
    },
}

UI_MODE_ARRAY = {
    "en": ["Follow system", "Light", "Dark"],
    "zhTW": ["跟隨系統", "淺色", "深色"],
    "vi": ["Theo hệ thống", "Sáng", "Tối"],
    "ru": ["Как в системе", "Светлая", "Тёмная"],
    "fa": ["مثل سیستم", "روشن", "تیره"],
    "ar": ["حسب النظام", "فاتح", "داكن"],
    "az": ["Sistem kimi", "İşıq", "Qaranlıq"],
    "bn": ["সিস্টেম অনুযায়ী", "হালকা", "গাঢ়"],
    "bqi": ["مثل سیستم", "روشن", "تیره"],
}

LANGS = ["zh", "en", "zhTW", "vi", "ru", "fa", "ar", "az", "bn", "bqi"]


def escape(text: str) -> str:
    text = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;")
    text = text.replace("\n", "\\n")
    return text.replace("'", "\\'").replace('"', '\\"')


def load() -> tuple[list[str], dict[str, dict[str, str]]]:
    rows = [line.split("\t") for line in TSV.read_text(encoding="utf-8-sig").splitlines() if line]
    header = rows[0]
    if header[:3] != ["key", "module", "zh"] or header[3:] != LANGS[1:]:
        sys.exit(f"translations.tsv 表头不对：{header}")
    order, data = [], {}
    for cells in rows[1:]:
        if len(cells) != 3 + len(LANGS) - 1:
            sys.exit(f"列数不对：{cells[0]} ({len(cells)})")
        key = cells[0]
        order.append(key)
        data[key] = dict(zip(LANGS, cells[2:]))
        missing = [lang for lang in LANGS if not data[key][lang]]
        if missing:
            sys.exit(f"{key} 缺少 {missing}")
    return order, data


def main() -> None:
    order, data = load()
    for lang in LANGS:
        lines = ['<?xml version="1.0" encoding="utf-8"?>', "<resources>"]
        for key in order:
            value = data[key][lang]
            if key in PLURAL_FORMS:
                lines.append(f'    <plurals name="{key}">')
                forms = {"other": value}
                forms.update(PLURAL_FORMS[key].get(lang, {}))
                for quantity in ["zero", "one", "two", "few", "many", "other"]:
                    if quantity in forms:
                        lines.append(
                            f'        <item quantity="{quantity}">{escape(forms[quantity])}</item>'
                        )
                lines.append("    </plurals>")
            else:
                lines.append(f'    <string name="{key}">{escape(value)}</string>')
        if lang in UI_MODE_ARRAY:
            lines.append('    <string-array name="ui_mode_night">')
            lines.extend(f"        <item>{escape(item)}</item>" for item in UI_MODE_ARRAY[lang])
            lines.append("    </string-array>")
        lines.append("</resources>")
        target = RES / FOLDER[lang] / "strings.xml"
        target.parent.mkdir(parents=True, exist_ok=True)
        target.write_text("\n".join(lines) + "\n", encoding="utf-8")
    print(f"已写入 {len(order)} 条文案 × {len(LANGS)} 种语言")


if __name__ == "__main__":
    main()
