// =============================================================================
// SYNWAVE - DabLanguages.kt
// Copyright (C) 2026 JuanenRac (Electro Hobby 3D) <electrohobby3d@gmail.com>
// GPL-3.0-or-later - see LICENSE
// =============================================================================
// The language codes of a DAB service (ETSI TS 101 756, tables 9 and 10) with the ISO 639 tag their name is taken from.
// The names are those of the phone's own language data, so they follow the language of the application.
package es.electrohobby3d.synwave.model

import java.util.Locale

private const val TABLE = (
    "01 sq,02 br,03 ca,04 hr,05 cy,06 cs,07 da,08 de,09 en,0A es,0B eo,0C et,0D eu,0E fo,0F fr,10 fy,11 ga,12 gd,13 gl,14 is," +
        "15 it,16 se,17 la,18 lv,19 lb,1A lt,1B hu,1C mt,1D nl,1E no,1F oc,20 pl,21 pt,22 ro,23 rm,24 sr,25 sk,26 sl,27 fi,28 sv," +
        "29 tr,2A nl-BE,2B wa,45 zu,46 vi,47 uz,48 ur,49 uk,4A th,4B te,4C tt,4D ta,4E tg,4F sw,50 srn,51 so,52 si,53 sn,54 sh," +
        "55 rue,56 ru,57 qu,58 ps,59 pa,5A fa,5B pap,5C or,5D ne,5E nr,5F mr,60 ro-MD,61 ms,62 mg,63 mk,64 lo,65 ko,66 km,67 kk," +
        "68 kn,69 ja,6A id,6B hi,6C he,6D ha,6E gn,6F gu,70 el,71 ka,72 ff,73 prs,74 cv,75 zh,76 my,77 bg,78 bn,79 be,7A bm," +
        "7B az,7C as,7D hy,7E ar,7F am"
    )

/** Code to language tag, in the order of the standard. */
val DAB_LANGUAGES: Map<Int, String> = TABLE.split(',').associate { entry ->
    val (code, tag) = entry.split(' ')
    code.toInt(16) to tag
}

/** The name of a code in [locale]; the code in hexadecimal for one not in the table. */
fun dabLanguageName(code: Int, locale: Locale): String {
    val tag = DAB_LANGUAGES[code] ?: return "0x%02X".format(code)
    val name = Locale.forLanguageTag(tag).getDisplayName(locale).ifEmpty { tag }
    return name.replaceFirstChar { it.titlecase(locale) }
}

/** The codes sorted by their name in [locale], for a list a person reads. */
fun dabLanguagesByName(locale: Locale): List<Pair<Int, String>> {
    val order = java.text.Collator.getInstance(locale)
    return DAB_LANGUAGES.keys.map { it to dabLanguageName(it, locale) }.sortedWith { a, b -> order.compare(a.second, b.second) }
}
