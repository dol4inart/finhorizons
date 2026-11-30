package dev.finhorizons.core.io

enum class CellStyle {
    DEFAULT,
    TITLE,
    HEADER,
    MONEY,
    FACT,
    GROUP_SALMON,
    GROUP_YELLOW,
    GROUP_GREEN,
    NEGATIVE,
    BOLD,
}

data class XlsxCell(
    val text: String? = null,
    val number: Double? = null,
    val style: CellStyle = CellStyle.DEFAULT,
) {
    companion object {
        fun text(value: String, style: CellStyle = CellStyle.DEFAULT) = XlsxCell(text = value, style = style)
        fun number(value: Double, style: CellStyle = CellStyle.DEFAULT) = XlsxCell(number = value, style = style)
        fun empty() = XlsxCell()
    }
}

data class XlsxSheet(
    val name: String,
    val rows: List<List<XlsxCell>>,
)

expect object XlsxIO {
    fun write(sheets: List<XlsxSheet>): ByteArray
    fun read(bytes: ByteArray): List<XlsxSheet>
}
