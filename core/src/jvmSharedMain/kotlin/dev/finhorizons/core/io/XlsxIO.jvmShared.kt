package dev.finhorizons.core.io

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import javax.xml.parsers.DocumentBuilderFactory
import org.w3c.dom.Element

actual object XlsxIO {

    private const val NS = "http://schemas.openxmlformats.org/spreadsheetml/2006/main"
    private const val NS_R = "http://schemas.openxmlformats.org/officeDocument/2006/relationships"

    private val styleXf = mapOf(
        CellStyle.DEFAULT to 0,
        CellStyle.TITLE to 1,
        CellStyle.HEADER to 2,
        CellStyle.MONEY to 3,
        CellStyle.FACT to 4,
        CellStyle.GROUP_SALMON to 5,
        CellStyle.GROUP_YELLOW to 6,
        CellStyle.GROUP_GREEN to 7,
        CellStyle.NEGATIVE to 8,
        CellStyle.BOLD to 9,
    )

    actual fun write(sheets: List<XlsxSheet>): ByteArray {
        val out = ByteArrayOutputStream()
        ZipOutputStream(out).use { zip ->
            put(zip, "[Content_Types].xml", contentTypes(sheets.size))
            put(zip, "_rels/.rels", rootRels)
            put(zip, "xl/workbook.xml", workbookXml(sheets))
            put(zip, "xl/_rels/workbook.xml.rels", workbookRels(sheets.size))
            put(zip, "xl/styles.xml", stylesXml)
            sheets.forEachIndexed { i, sheet ->
                put(zip, "xl/worksheets/sheet${i + 1}.xml", sheetXml(sheet))
            }
        }
        return out.toByteArray()
    }

    actual fun read(bytes: ByteArray): List<XlsxSheet> {
        val entries = mutableMapOf<String, ByteArray>()
        ZipInputStream(ByteArrayInputStream(bytes)).use { zip ->
            var e = zip.nextEntry
            while (e != null) {
                entries[e.name] = zip.readBytes()
                e = zip.nextEntry
            }
        }
        val docFactory = DocumentBuilderFactory.newInstance().apply { isNamespaceAware = true }
        fun parse(name: String): Element {
            val bytes = entries[name] ?: throw IllegalStateException("повреждённый XLSX: отсутствует $name")
            return docFactory.newDocumentBuilder().parse(ByteArrayInputStream(bytes)).documentElement
        }

        val sharedStrings = entries["xl/sharedStrings.xml"]?.let { xml ->
            val root = docFactory.newDocumentBuilder().parse(ByteArrayInputStream(xml)).documentElement
            root.getElementsByTagNameNS(NS, "si").let { list ->
                (0 until list.length).map { i ->
                    val si = list.item(i) as Element
                    si.getElementsByTagNameNS(NS, "t").let { ts ->
                        (0 until ts.length).joinToString("") { ts.item(it).textContent }
                    }
                }
            }
        } ?: emptyList()

        val workbook = parse("xl/workbook.xml")
        val rels = parse("xl/_rels/workbook.xml.rels")
        val relTargets = mutableMapOf<String, String>()
        rels.getElementsByTagNameNS("http://schemas.openxmlformats.org/package/2006/relationships", "Relationship").let { list ->
            (0 until list.length).forEach { i ->
                val r = list.item(i) as Element
                relTargets[r.getAttribute("Id")] = r.getAttribute("Target")
            }
        }

        val sheetsEl = workbook.getElementsByTagNameNS(NS, "sheet")
        return (0 until sheetsEl.length).map { i ->
            val sheetEl = sheetsEl.item(i) as Element
            val name = sheetEl.getAttribute("name")
            val rid = sheetEl.getAttributeNS(NS_R, "id")
            val target = relTargets[rid] ?: "worksheets/sheet${i + 1}.xml"
            val path = if (target.startsWith("/")) target.removePrefix("/") else "xl/$target"
            if (entries[path] == null) return@map XlsxSheet(name, emptyList())
            val sheetXml = parse(path)
            val rows = mutableListOf<List<XlsxCell>>()
            sheetXml.getElementsByTagNameNS(NS, "row").let { rowList ->
                (0 until rowList.length).forEach { ri ->
                    val rowEl = rowList.item(ri) as Element
                    val cells = mutableMapOf<Int, XlsxCell>()
                    rowEl.getElementsByTagNameNS(NS, "c").let { cellList ->
                        (0 until cellList.length).forEach { ci ->
                            val c = cellList.item(ci) as Element
                            val col = colIndex(c.getAttribute("r"))
                            val type = c.getAttribute("t")
                            val v = c.getElementsByTagNameNS(NS, "v").let { it.item(0)?.textContent }
                            val isText = c.getElementsByTagNameNS(NS, "is").let { isEl ->
                                if (isEl.length > 0) {
                                    (isEl.item(0) as Element).getElementsByTagNameNS(NS, "t").let { ts ->
                                        (0 until ts.length).joinToString("") { ts.item(it).textContent }
                                    }
                                } else null
                            }
                            cells[col] = when {
                                type == "s" && v != null -> XlsxCell(text = sharedStrings.getOrNull(v.toInt()))
                                type == "inlineStr" -> XlsxCell(text = isText)
                                type == "str" -> XlsxCell(text = v)
                                type == "b" -> XlsxCell(text = if (v == "1") "TRUE" else "FALSE")
                                v != null -> v.toDoubleOrNull()?.let { XlsxCell(number = it) } ?: XlsxCell(text = v)
                                isText != null -> XlsxCell(text = isText)
                                else -> XlsxCell()
                            }
                        }
                    }
                    val width = (cells.keys.maxOrNull() ?: -1) + 1
                    rows.add((0 until width).map { cells[it] ?: XlsxCell() })
                }
            }
            XlsxSheet(name, rows)
        }
    }

    private fun colIndex(ref: String): Int {
        var n = 0
        for (ch in ref) {
            if (ch.isLetter()) n = n * 26 + (ch.uppercaseChar() - 'A' + 1) else break
        }
        return n - 1
    }

    private fun colRef(index: Int): String {
        var n = index + 1
        val sb = StringBuilder()
        while (n > 0) {
            val rem = (n - 1) % 26
            sb.insert(0, ('A' + rem))
            n = (n - 1) / 26
        }
        return sb.toString()
    }

    private fun put(zip: ZipOutputStream, name: String, content: String) {
        zip.putNextEntry(ZipEntry(name))
        zip.write(content.toByteArray(Charsets.UTF_8))
        zip.closeEntry()
    }

    private fun esc(s: String): String =
        s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;").replace("\"", "&quot;")

    private fun contentTypes(sheetCount: Int): String {
        val sheets = (1..sheetCount).joinToString("") {
            "<Override PartName=\"/xl/worksheets/sheet$it.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.worksheet+xml\"/>"
        }
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Types xmlns=\"http://schemas.openxmlformats.org/package/2006/content-types\">" +
            "<Default Extension=\"rels\" ContentType=\"application/vnd.openxmlformats-package.relationships+xml\"/>" +
            "<Default Extension=\"xml\" ContentType=\"application/xml\"/>" +
            "<Override PartName=\"/xl/workbook.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.sheet.main+xml\"/>" +
            "<Override PartName=\"/xl/styles.xml\" ContentType=\"application/vnd.openxmlformats-officedocument.spreadsheetml.styles+xml\"/>" +
            sheets +
            "</Types>"
    }

    private val rootRels: String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">" +
            "<Relationship Id=\"rId1\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument\" Target=\"xl/workbook.xml\"/>" +
            "</Relationships>"

    private fun workbookXml(sheets: List<XlsxSheet>): String {
        val els = sheets.mapIndexed { i, s ->
            "<sheet name=\"${esc(s.name)}\" sheetId=\"${i + 1}\" r:id=\"rId${i + 1}\"/>"
        }.joinToString("")
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<workbook xmlns=\"$NS\" xmlns:r=\"$NS_R\"><sheets>$els</sheets></workbook>"
    }

    private fun workbookRels(sheetCount: Int): String {
        val rels = (1..sheetCount).joinToString("") {
            "<Relationship Id=\"rId$it\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/worksheet\" Target=\"worksheets/sheet$it.xml\"/>"
        } + "<Relationship Id=\"rId${sheetCount + 1}\" Type=\"http://schemas.openxmlformats.org/officeDocument/2006/relationships/styles\" Target=\"styles.xml\"/>"
        return "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<Relationships xmlns=\"http://schemas.openxmlformats.org/package/2006/relationships\">$rels</Relationships>"
    }

    private val stylesXml: String =
        "<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>" +
            "<styleSheet xmlns=\"$NS\">" +
            "<numFmts count=\"1\"><numFmt numFmtId=\"164\" formatCode=\"#,##0.00 &quot;₽&quot;\"/></numFmts>" +
            "<fonts count=\"5\">" +
            "<font><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"14\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><color rgb=\"FFFFFFFF\"/><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><color rgb=\"FF9C0006\"/><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "<font><b/><sz val=\"11\"/><name val=\"Calibri\"/></font>" +
            "</fonts>" +
            "<fills count=\"6\">" +
            "<fill><patternFill patternType=\"none\"/></fill>" +
            "<fill><patternFill patternType=\"gray125\"/></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FF303030\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFFFA07A\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFFFF6C9\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "<fill><patternFill patternType=\"solid\"><fgColor rgb=\"FFE2EFDA\"/><bgColor indexed=\"64\"/></patternFill></fill>" +
            "</fills>" +
            "<cellXfs count=\"10\">" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\"/>" +
            "<xf numFmtId=\"0\" fontId=\"1\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"2\" fillId=\"2\" borderId=\"0\" xfId=\"0\" applyFont=\"1\" applyFill=\"1\"/>" +
            "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\"/>" +
            "<xf numFmtId=\"164\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyFill=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"3\" borderId=\"0\" xfId=\"0\" applyFill=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"4\" borderId=\"0\" xfId=\"0\" applyFill=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"0\" fillId=\"5\" borderId=\"0\" xfId=\"0\" applyFill=\"1\"/>" +
            "<xf numFmtId=\"164\" fontId=\"3\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyNumberFormat=\"1\" applyFont=\"1\"/>" +
            "<xf numFmtId=\"0\" fontId=\"4\" fillId=\"0\" borderId=\"0\" xfId=\"0\" applyFont=\"1\"/>" +
            "</cellXfs>" +
            "</styleSheet>"

    private fun sheetXml(sheet: XlsxSheet): String {
        val sb = StringBuilder()
        sb.append("<?xml version=\"1.0\" encoding=\"UTF-8\" standalone=\"yes\"?>")
        sb.append("<worksheet xmlns=\"$NS\"><sheetData>")
        sheet.rows.forEachIndexed { ri, row ->
            sb.append("<row r=\"${ri + 1}\">")
            row.forEachIndexed { ci, cell ->
                if (cell.text == null && cell.number == null) return@forEachIndexed
                val ref = colRef(ci) + (ri + 1)
                val s = styleXf[cell.style] ?: 0
                if (cell.text != null) {
                    sb.append("<c r=\"$ref\" t=\"inlineStr\" s=\"$s\"><is><t xml:space=\"preserve\">${esc(cell.text)}</t></is></c>")
                } else {
                    val v = cell.number!!
                    val vs = if (v == v.toLong().toDouble()) v.toLong().toString() else v.toString()
                    sb.append("<c r=\"$ref\" s=\"$s\"><v>$vs</v></c>")
                }
            }
            sb.append("</row>")
        }
        sb.append("</sheetData></worksheet>")
        return sb.toString()
    }
}
