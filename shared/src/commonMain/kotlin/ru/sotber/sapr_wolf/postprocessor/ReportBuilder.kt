package ru.sotber.sapr_wolf.postprocessor

import ru.sotber.sapr_wolf.model.Construction
import ru.sotber.sapr_wolf.model.nodeCount
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

private const val REPORT_ROUNDING_EPS = 1e-12
private const val REPORT_SCI_ZERO_EPS = 1e-15
private const val REPORT_SCI_LOWER_BOUND = 1e-3
private const val REPORT_SCI_UPPER_BOUND = 1e4
private const val REPORT_SCI_LOWER_EXP = -3
private const val REPORT_SCI_UPPER_EXP = 4
private const val REPORT_SCI_DIGITS = 3
private const val REPORT_SUBNORMAL_THRESHOLD = 300
private const val REPORT_SUBNORMAL_STEP = 150
private const val REPORT_SUBNORMAL_FACTOR = 1e150

enum class ReportFormat(val extension: String) {
    Html("html"),
    Text("txt"),
}

fun buildReport(
    construction: Construction,
    displacements: DoubleArray,
    projectName: String? = null,
    format: ReportFormat = ReportFormat.Text,
    isDarkTheme: Boolean = false,
): String = when (format) {
    ReportFormat.Text -> buildTextReport(construction, displacements, projectName)
    ReportFormat.Html -> buildHtmlReport(construction, displacements, projectName, isDarkTheme)
}

fun buildTextReport(
    construction: Construction,
    displacements: DoubleArray,
    projectName: String? = null,
): String {
    val reactions = calculateReactions(construction, displacements)
    val equilibriumResidual = calculateEquilibriumResidual(construction, reactions)
    val strengths = analyzeStrength(construction, displacements)
    val summary = summarizePostprocessor(construction, displacements, strengths)
    val resolvedName = projectName?.takeIf { it.isNotBlank() } ?: "Без названия"

    val sb = StringBuilder()
    sb.appendLine("================================================================================")
    sb.appendLine("ОТЧЁТ ПО РАСЧЁТУ СТЕРЖНЕВОЙ СИСТЕМЫ (SAPR-WOLF)")
    sb.appendLine("================================================================================")
    sb.appendLine("Проект:    $resolvedName")
    sb.appendLine("Стержней:  ${construction.rods.size}")
    sb.appendLine("Узлов:     ${construction.nodeCount}")
    sb.appendLine(formatSupportsSummary(construction.fixedNodes))
    sb.appendLine()

    sb.appendLine("1. ИСХОДНЫЕ ДАННЫЕ - СТЕРЖНИ")
    sb.appendLine("--------------------------------------------------------------------------------")
    sb.appendLine(formatRow("Стержень", "L", "A", "E", "[σ]", "q"))
    sb.appendLine("--------------------------------------------------------------------------------")
    construction.rods.forEachIndexed { rodIndex, rod ->
        sb.appendLine(
            formatRow(
                "${rodIndex + 1}",
                formatReportNumber(rod.length),
                formatReportNumber(rod.crossSectionArea),
                formatReportNumber(rod.elasticModulus),
                formatReportNumber(rod.allowableStress),
                formatReportNumber(rod.distributedLoad),
            )
        )
    }
    sb.appendLine()

    sb.appendLine("2. РЕЗУЛЬТАТЫ ПО УЗЛАМ (ПЕРЕМЕЩЕНИЯ, СИЛЫ, РЕАКЦИИ)")
    sb.appendLine("--------------------------------------------------------------------------------")
    sb.appendLine(formatRow("Узел", "Опора", "F", "Δ", "R", ""))
    sb.appendLine("--------------------------------------------------------------------------------")
    for (nodeIndex in 0 until construction.nodeCount) {
        val isFixed = nodeIndex in construction.fixedNodes
        val force = construction.nodeForces.getOrElse(nodeIndex) { 0.0 }
        val displacement = displacements.getOrElse(nodeIndex) { 0.0 }
        val reaction = reactions[nodeIndex]
        sb.appendLine(
            formatRow(
                "${nodeIndex + 1}",
                if (isFixed) "да" else "нет",
                formatReportNumber(force),
                formatReportNumber(displacement),
                reaction?.let(::formatReportNumber) ?: "-",
                "",
            )
        )
    }
    sb.appendLine("Невязка статического равновесия ΣR + ΣF + Σ(q·L) = ${formatReportNumber(equilibriumResidual)}")
    sb.appendLine()

    sb.appendLine("3. НАПРЯЖЁННО-ДЕФОРМИРОВАННОЕ СОСТОЯНИЕ СТЕРЖНЕЙ (x = 0 и x = L)")
    sb.appendLine("--------------------------------------------------------------------------------")
    sb.appendLine(formatRow("Стержень", "x", "Nx", "σx", "Ux", ""))
    sb.appendLine("--------------------------------------------------------------------------------")
    construction.rods.forEachIndexed { rodIndex, rod ->
        val leftSection = calculateSection(construction, displacements, rodIndex, 0.0)
        val rightSection = calculateSection(construction, displacements, rodIndex, rod.length)
        sb.appendLine(
            formatRow(
                "${rodIndex + 1}",
                "0",
                formatReportNumber(leftSection.axialForce),
                formatReportNumber(leftSection.normalStress),
                formatReportNumber(leftSection.displacement),
                "",
            )
        )
        sb.appendLine(
            formatRow(
                "${rodIndex + 1}",
                formatReportNumber(rod.length),
                formatReportNumber(rightSection.axialForce),
                formatReportNumber(rightSection.normalStress),
                formatReportNumber(rightSection.displacement),
                "",
            )
        )
    }
    sb.appendLine()

    sb.appendLine("4. ПРОВЕРКА ПРОЧНОСТИ")
    sb.appendLine("--------------------------------------------------------------------------------")
    sb.appendLine(formatRow("Стержень", "σ_max", "[σ]", "n = [σ]/σ_max", "Статус", ""))
    sb.appendLine("--------------------------------------------------------------------------------")
    for (strength in strengths) {
        sb.appendLine(
            formatRow(
                "${strength.rodIndex + 1}",
                formatReportNumber(strength.maxStress),
                formatReportNumber(strength.allowableStress),
                formatReportNumber(strength.safetyFactor),
                if (strength.isSatisfied) "Выполнено" else "ПЕРЕГРУЗКА",
                "",
            )
        )
    }
    sb.appendLine()

    sb.appendLine("5. СВОДКА")
    sb.appendLine("--------------------------------------------------------------------------------")
    val mostLoadedText = summary.mostLoadedRodIndex?.let { "стержень ${it + 1} (n = ${formatReportNumber(summary.minSafetyFactor)})" } ?: "-"
    sb.appendLine("Самый нагруженный стержень: $mostLoadedText")
    sb.appendLine("Макс. |Nx|:                 ${formatReportNumber(summary.maxAbsAxialForce)}")
    sb.appendLine("Макс. |σx|:                 ${formatReportNumber(summary.maxAbsNormalStress)}")
    sb.appendLine("Макс. |Ux|:                 ${formatReportNumber(summary.maxAbsDisplacement)}")
    sb.appendLine(
        "Условие прочности:          " + if (summary.overloadedRodIndices.isEmpty()) {
            "выполнено"
        } else {
            "нарушено в стержнях: ${summary.overloadedRodIndices.joinToString(", ") { "${it + 1}" }}"
        }
    )

    return sb.toString()
}

fun buildHtmlReport(
    construction: Construction,
    displacements: DoubleArray,
    projectName: String? = null,
    isDarkTheme: Boolean = false,
): String {
    val reactions = calculateReactions(construction, displacements)
    val equilibriumResidual = calculateEquilibriumResidual(construction, reactions)
    val strengths = analyzeStrength(construction, displacements)
    val summary = summarizePostprocessor(construction, displacements, strengths)
    val rawName = projectName?.takeIf { it.isNotBlank() } ?: "Без названия"
    val resolvedName = escapeHtml(rawName)
    val cssPrintTitle = escapeCssString("Отчёт SAPR-WOLF - $rawName")
    val initialTheme = if (isDarkTheme) "dark" else "light"
    val initialThemeLabel = if (isDarkTheme) "Светлая тема" else "Тёмная тема"

    val supportsText = formatSupportsSummary(construction.fixedNodes)

    val sb = StringBuilder()
    sb.appendLine("<!DOCTYPE html>")
    sb.appendLine("<html lang=\"ru\" data-theme=\"$initialTheme\" data-sci=\"off\">")
    sb.appendLine("<head>")
    sb.appendLine("  <meta charset=\"UTF-8\">")
    sb.appendLine("  <meta name=\"viewport\" content=\"width=device-width, initial-scale=1.0\">")
    sb.appendLine("  <title>Отчёт SAPR-WOLF - $resolvedName</title>")
    sb.appendLine("  <style>")
    appendReportCss(sb, cssPrintTitle)
    sb.appendLine("  </style>")
    sb.appendLine("</head>")
    sb.appendLine("<body>")
    sb.appendLine("<div class=\"container\">")
    sb.appendLine("  <header class=\"report-header\">")
    sb.appendLine("    <div class=\"report-title-block\">")
    sb.appendLine("      <h1>Отчёт по расчёту стержневой системы</h1>")
    sb.appendLine("      <div class=\"meta\">Проект: <strong>$resolvedName</strong> · Стержней: ${construction.rods.size} · Узлов: ${construction.nodeCount} · $supportsText</div>")
    sb.appendLine("    </div>")
    sb.appendLine("    <div class=\"report-toolbar\" role=\"toolbar\" aria-label=\"Управление отчётом\">")
    sb.appendLine("      <button type=\"button\" id=\"toggle-sci\" class=\"toolbar-btn\" aria-pressed=\"false\" title=\"Переключить адаптивное отображение чисел через E\">Формат E</button>")
    sb.appendLine("      <button type=\"button\" id=\"toggle-theme\" class=\"toolbar-btn\" title=\"Переключить светлую и тёмную тему\">$initialThemeLabel</button>")
    sb.appendLine("      <button type=\"button\" id=\"btn-print\" class=\"toolbar-btn toolbar-btn-primary\" title=\"Печать или сохранение в PDF\">Печать / PDF</button>")
    sb.appendLine("    </div>")
    sb.appendLine("  </header>")

    val overloadedRodIndices = summary.overloadedRodIndices.toSet()
    val diagramSvg = buildConstructionAndEpuresSvg(
        construction = construction,
        displacements = displacements,
        overloadedRodIndices = overloadedRodIndices,
    )
    if (diagramSvg.isNotEmpty()) {
        sb.appendLine("  <div class=\"section-header\">")
        sb.appendLine("    <h2>1. Конструкция, расчётная схема и эпюры</h2>")
        sb.appendLine("    <div class=\"epure-controls\" role=\"group\" aria-label=\"Выбор эпюр\">")
        sb.appendLine("      <button type=\"button\" class=\"seg-btn active\" data-epure-filter=\"all\" aria-pressed=\"true\">Все</button>")
        sb.appendLine("      <button type=\"button\" class=\"seg-btn\" data-epure-filter=\"axialforce\" aria-pressed=\"false\">N<sub>x</sub></button>")
        sb.appendLine("      <button type=\"button\" class=\"seg-btn\" data-epure-filter=\"normalstress\" aria-pressed=\"false\">σ<sub>x</sub></button>")
        sb.appendLine("      <button type=\"button\" class=\"seg-btn\" data-epure-filter=\"displacement\" aria-pressed=\"false\">U<sub>x</sub></button>")
        sb.appendLine("    </div>")
        sb.appendLine("  </div>")
        sb.appendLine("  <div class=\"diagram-block\">")
        sb.append(diagramSvg)
        sb.appendLine("  </div>")
    }

    sb.appendLine("  <h2>2. Исходные данные: стержни</h2>")
    sb.appendLine("  <div class=\"table-wrap\"><table>")
    sb.appendLine("    <thead><tr><th>Стержень</th><th>L</th><th>A</th><th>E</th><th>[σ]</th><th>q</th></tr></thead>")
    sb.appendLine("    <tbody>")
    construction.rods.forEachIndexed { rodIndex, rod ->
        sb.appendLine(
            "      <tr><td>${rodIndex + 1}</td>" +
                "<td>${htmlNum(rod.length)}</td>" +
                "<td>${htmlNum(rod.crossSectionArea)}</td>" +
                "<td>${htmlNum(rod.elasticModulus)}</td>" +
                "<td>${htmlNum(rod.allowableStress)}</td>" +
                "<td>${htmlNum(rod.distributedLoad)}</td></tr>"
        )
    }
    sb.appendLine("    </tbody>")
    sb.appendLine("  </table></div>")

    sb.appendLine("  <h2>3. Результаты по узлам</h2>")
    sb.appendLine("  <div class=\"table-wrap\"><table>")
    sb.appendLine("    <thead><tr><th>Узел</th><th>Опора</th><th>F</th><th>Δ</th><th>R</th></tr></thead>")
    sb.appendLine("    <tbody>")
    for (nodeIndex in 0 until construction.nodeCount) {
        val isFixed = nodeIndex in construction.fixedNodes
        val force = construction.nodeForces.getOrElse(nodeIndex) { 0.0 }
        val displacement = displacements.getOrElse(nodeIndex) { 0.0 }
        val reaction = reactions[nodeIndex]
        sb.appendLine(
            "      <tr><td>${nodeIndex + 1}</td>" +
                "<td>${if (isFixed) "да" else "нет"}</td>" +
                "<td>${htmlNum(force)}</td>" +
                "<td>${htmlNum(displacement)}</td>" +
                "<td>${reaction?.let(::htmlNum) ?: "-"}</td></tr>"
        )
    }
    sb.appendLine("    </tbody>")
    sb.appendLine("  </table></div>")
    sb.appendLine("  <div class=\"meta\">Невязка статического равновесия ΣR + ΣF + Σ(q·L) = <strong>${htmlNum(equilibriumResidual)}</strong></div>")

    sb.appendLine("  <h2>4. Напряжённо-деформированное состояние стержней</h2>")
    sb.appendLine("  <div class=\"table-wrap\"><table>")
    sb.appendLine("    <thead><tr><th>Стержень</th><th>x</th><th>N<sub>x</sub></th><th>σ<sub>x</sub></th><th>U<sub>x</sub></th></tr></thead>")
    sb.appendLine("    <tbody>")
    construction.rods.forEachIndexed { rodIndex, rod ->
        val leftSection = calculateSection(construction, displacements, rodIndex, 0.0)
        val rightSection = calculateSection(construction, displacements, rodIndex, rod.length)
        sb.appendLine(
            "      <tr><td>${rodIndex + 1}</td><td>${htmlNum(0.0)}</td>" +
                "<td>${htmlNum(leftSection.axialForce)}</td>" +
                "<td>${htmlNum(leftSection.normalStress)}</td>" +
                "<td>${htmlNum(leftSection.displacement)}</td></tr>"
        )
        sb.appendLine(
            "      <tr><td>${rodIndex + 1}</td><td>${htmlNum(rod.length)}</td>" +
                "<td>${htmlNum(rightSection.axialForce)}</td>" +
                "<td>${htmlNum(rightSection.normalStress)}</td>" +
                "<td>${htmlNum(rightSection.displacement)}</td></tr>"
        )
    }
    sb.appendLine("    </tbody>")
    sb.appendLine("  </table></div>")

    sb.appendLine("  <h2>5. Проверка прочности</h2>")
    sb.appendLine("  <div class=\"table-wrap\"><table>")
    sb.appendLine("    <thead><tr><th>Стержень</th><th>σ<sub>max</sub></th><th>[σ]</th><th>Запас n<sub>p</sub></th><th>Статус</th></tr></thead>")
    sb.appendLine("    <tbody>")
    for (strength in strengths) {
        val statusClass = if (strength.isSatisfied) "ok" else "overload"
        val statusLabel = if (strength.isSatisfied) "Выполнено" else "Перегрузка (n < 1)"
        sb.appendLine(
            "      <tr class=\"${if (strength.isSatisfied) "" else "overload"}\">" +
                "<td>${strength.rodIndex + 1}</td>" +
                "<td>${htmlNum(strength.maxStress)}</td>" +
                "<td>${htmlNum(strength.allowableStress)}</td>" +
                "<td>${htmlNum(strength.safetyFactor)}</td>" +
                "<td class=\"$statusClass\">$statusLabel</td></tr>"
        )
    }
    sb.appendLine("    </tbody>")
    sb.appendLine("  </table></div>")

    sb.appendLine("  <h2>6. Сводка</h2>")
    val mostLoadedHtml = summary.mostLoadedRodIndex?.let {
        "Стержень ${it + 1} (n = ${htmlNum(summary.minSafetyFactor)})"
    } ?: "-"
    val strengthSummaryText = if (summary.overloadedRodIndices.isEmpty()) {
        "Выполнено"
    } else {
        "Перегрузка: стержни ${summary.overloadedRodIndices.joinToString(", ") { "${it + 1}" }}"
    }
    sb.appendLine("  <div class=\"summary\">")
    sb.appendLine("    <div class=\"card\"><div class=\"card-label\">Самый нагруженный стержень</div><div class=\"card-value\">$mostLoadedHtml</div></div>")
    sb.appendLine("    <div class=\"card\"><div class=\"card-label\">Условие прочности</div><div class=\"card-value ${if (summary.overloadedRodIndices.isEmpty()) "ok" else "overload-text"}\">$strengthSummaryText</div></div>")
    sb.appendLine("    <div class=\"card\"><div class=\"card-label\">Макс. |N<sub>x</sub>| / |σ<sub>x</sub>|</div><div class=\"card-value\">${htmlNum(summary.maxAbsAxialForce)} / ${htmlNum(summary.maxAbsNormalStress)}</div></div>")
    sb.appendLine("    <div class=\"card\"><div class=\"card-label\">Макс. |U<sub>x</sub>|</div><div class=\"card-value\">${htmlNum(summary.maxAbsDisplacement)}</div></div>")
    sb.appendLine("  </div>")

    sb.appendLine("</div>")
    appendReportScript(sb)
    sb.appendLine("</body>")
    sb.appendLine("</html>")

    return sb.toString()
}

private fun appendReportCss(sb: StringBuilder, cssPrintTitle: String) {
    sb.appendLine(
        """
    :root, [data-theme="light"] {
      color-scheme: light;
      --print-title: "$cssPrintTitle";
      --print-date: "";
      --print-file: "";
      --bg: #f2f2f4;
      --surface: #ffffff;
      --surface-variant: rgba(0, 0, 0, 0.04);
      --surface-hover: rgba(0, 0, 0, 0.07);
      --active-pill-bg: rgba(0, 0, 0, 0.11);
      --text: #111113;
      --text-muted: #6e6e73;
      --border: rgba(0, 0, 0, 0.08);
      --border-strong: rgba(0, 0, 0, 0.16);
      --accent-bg: #111113;
      --accent-fg: #ffffff;
      --ok: #15803d;
      --error: #d92d20;
      --error-bg: rgba(217, 45, 32, 0.10);
      --svg-canvas-base: #f8f8fa;
      --svg-canvas-dots: rgba(0, 0, 0, 0.09);
      --svg-axis: rgba(0, 0, 0, 0.16);
      --svg-rod-fill: rgba(0, 0, 0, 0.04);
      --svg-rod-border: rgba(0, 0, 0, 0.16);
      --svg-rod-overload-fill: rgba(217, 45, 32, 0.22);
      --svg-rod-overload-border: #d92d20;
      --svg-node-fill: rgba(255, 255, 255, 0.60);
      --svg-node-border: rgba(0, 0, 0, 0.16);
      --svg-on-node: #111113;
      --svg-force-load: #111113;
      --svg-dimension: #6e6e73;
      --svg-support-hatch: #6e6e73;
      --svg-epure-axis: #111113;
      --svg-epure-guide: #6e6e73;
      --svg-epure-stroke: #111113;
      --svg-epure-hatch: rgba(17, 17, 19, 0.75);
      --svg-epure-fill: rgba(17, 17, 19, 0.05);
      --svg-epure-label: #111113;
    }
    [data-theme="dark"] {
      color-scheme: dark;
      --bg: #0b0b0d;
      --surface: #1e1e22;
      --surface-variant: rgba(255, 255, 255, 0.06);
      --surface-hover: rgba(255, 255, 255, 0.10);
      --active-pill-bg: rgba(255, 255, 255, 0.16);
      --text: #f5f5f7;
      --text-muted: #a1a1a6;
      --border: rgba(255, 255, 255, 0.10);
      --border-strong: rgba(255, 255, 255, 0.18);
      --accent-bg: #f5f5f7;
      --accent-fg: #0b0b0d;
      --ok: #4ade80;
      --error: #f7768e;
      --error-bg: rgba(247, 118, 142, 0.14);
      --svg-canvas-base: #101012;
      --svg-canvas-dots: rgba(255, 255, 255, 0.07);
      --svg-axis: rgba(255, 255, 255, 0.18);
      --svg-rod-fill: rgba(255, 255, 255, 0.06);
      --svg-rod-border: rgba(255, 255, 255, 0.18);
      --svg-rod-overload-fill: rgba(247, 118, 142, 0.22);
      --svg-rod-overload-border: #f7768e;
      --svg-node-fill: rgba(44, 44, 50, 0.72);
      --svg-node-border: rgba(255, 255, 255, 0.18);
      --svg-on-node: #f5f5f7;
      --svg-force-load: #f5f5f7;
      --svg-dimension: #a1a1a6;
      --svg-support-hatch: #8e8e93;
      --svg-epure-axis: #f5f5f7;
      --svg-epure-guide: #a1a1a6;
      --svg-epure-stroke: #f5f5f7;
      --svg-epure-hatch: rgba(245, 245, 247, 0.72);
      --svg-epure-fill: rgba(245, 245, 247, 0.06);
      --svg-epure-label: #f5f5f7;
    }
    * { box-sizing: border-box; }
    body {
      font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
      color: var(--text);
      background: var(--bg);
      margin: 28px;
      line-height: 1.5;
      transition: background-color 180ms ease, color 180ms ease;
    }
    .container {
      max-width: 980px;
      margin: 0 auto;
      background: var(--surface);
      border: 1px solid var(--border-strong);
      border-radius: 14px;
      padding: 28px 32px;
      transition: background-color 180ms ease, border-color 180ms ease;
    }
    .report-header {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: 16px;
      margin-bottom: 12px;
    }
    .report-title-block { min-width: 260px; flex: 1; }
    .report-toolbar {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 8px;
    }
    .toolbar-btn {
      appearance: none;
      border: 1px solid var(--border-strong);
      background: var(--surface-variant);
      color: var(--text);
      border-radius: 8px;
      padding: 6px 12px;
      font: 500 12.5px/1.2 inherit;
      cursor: pointer;
      transition: background-color 150ms ease, border-color 150ms ease, color 150ms ease;
    }
    .toolbar-btn:hover { background: var(--surface-hover); }
    .toolbar-btn[aria-pressed="true"] {
      background: var(--active-pill-bg);
      border-color: var(--text);
      font-weight: 600;
    }
    #toggle-sci { min-width: 92px; text-align: center; }
    #toggle-theme { min-width: 118px; text-align: center; }
    .toolbar-btn-primary {
      background: var(--accent-bg);
      color: var(--accent-fg);
      border-color: var(--accent-bg);
      font-weight: 600;
    }
    .toolbar-btn-primary:hover { opacity: 0.88; background: var(--accent-bg); }
    .section-header {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: 12px;
      border-bottom: 1px solid var(--border);
      margin: 24px 0 10px 0;
      padding-bottom: 6px;
    }
    .section-header h2 {
      margin: 0;
      border-bottom: none;
      padding-bottom: 0;
    }
    .epure-controls {
      display: inline-flex;
      align-items: center;
      gap: 4px;
      padding: 3px;
      border-radius: 10px;
      background: var(--surface-variant);
      border: 1px solid var(--border);
    }
    .seg-btn {
      appearance: none;
      border: none;
      background: transparent;
      color: var(--text-muted);
      border-radius: 7px;
      padding: 4px 10px;
      font: 500 12px/1.2 inherit;
      cursor: pointer;
      transition: background-color 140ms ease, color 140ms ease;
    }
    .seg-btn:hover { color: var(--text); background: var(--surface-hover); }
    .seg-btn.active {
      background: var(--active-pill-bg);
      color: var(--text);
      font-weight: 600;
    }
    h1 { font-size: 22px; margin: 0 0 6px 0; letter-spacing: -0.01em; }
    h2 { font-size: 15.5px; margin: 24px 0 10px 0; border-bottom: 1px solid var(--border); padding-bottom: 6px; }
    .meta { color: var(--text-muted); font-size: 13px; margin-bottom: 8px; }
    .meta strong { color: var(--text); }
    .table-wrap { width: 100%; overflow-x: auto; margin-bottom: 12px; }
    table { width: 100%; border-collapse: collapse; font-size: 13px; }
    th, td {
      border: 1px solid var(--border);
      padding: 7px 10px;
      text-align: right;
      font-variant-numeric: tabular-nums;
    }
    th { background: var(--surface-variant); font-weight: 600; color: var(--text); }
    td:first-child, th:first-child { text-align: left; }
    .num { font-family: ui-monospace, 'SFMono-Regular', Menlo, Monaco, Consolas, monospace; }
    .ok { color: var(--ok); }
    .overload { color: var(--error); background: var(--error-bg); }
    .overload-text { color: var(--error); }
    .summary { display: grid; grid-template-columns: repeat(2, minmax(0, 1fr)); gap: 10px; }
    .card {
      background: var(--surface-variant);
      border: 1px solid var(--border);
      border-radius: 10px;
      padding: 12px 14px;
      font-size: 13px;
    }
    .card-label { color: var(--text-muted); font-size: 12px; }
    .card-value { font-size: 15px; font-weight: 600; margin-top: 3px; }
    .diagram-block {
      margin: 12px 0 8px 0;
      border: 1px solid var(--border-strong);
      border-radius: 10px;
      overflow: hidden;
      background: var(--svg-canvas-base);
      break-inside: avoid;
    }
    .diagram-block svg { display: block; width: 100%; height: auto; }
    .svg-mono { font-family: ui-monospace, 'SFMono-Regular', Menlo, Monaco, Consolas, monospace; font-size: 12px; font-weight: 500; }
    .svg-epure-title { font-weight: 600; }
    @media (max-width: 640px) {
      body { margin: 12px; }
      .container { padding: 18px 16px; }
      .summary { grid-template-columns: 1fr; }
    }
    @page {
      margin: 14mm 12mm;
      @top-left {
        content: var(--print-date);
        font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        font-size: 9pt;
        color: #6e6e73;
      }
      @top-right {
        content: var(--print-title);
        font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        font-size: 9pt;
        color: #6e6e73;
      }
      @bottom-left {
        content: var(--print-file);
        font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        font-size: 9pt;
        color: #6e6e73;
      }
      @bottom-right {
        content: counter(page) "/" counter(pages);
        font-family: Inter, -apple-system, BlinkMacSystemFont, 'Segoe UI', Roboto, sans-serif;
        font-size: 9pt;
        color: #6e6e73;
      }
    }
    @media print {
      :root, [data-theme="dark"], [data-theme="light"] {
        color-scheme: light;
        --bg: #ffffff;
        --surface: #ffffff;
        --surface-variant: #f8f8fa;
        --text: #111113;
        --text-muted: #6e6e73;
        --border: #e5e5ea;
        --border-strong: #d1d1d6;
        --ok: #15803d;
        --error: #d92d20;
        --error-bg: #fef2f2;
        --svg-canvas-base: #f8f8fa;
        --svg-canvas-dots: rgba(0, 0, 0, 0.09);
        --svg-axis: rgba(0, 0, 0, 0.16);
        --svg-rod-fill: rgba(0, 0, 0, 0.04);
        --svg-rod-border: rgba(0, 0, 0, 0.16);
        --svg-rod-overload-fill: rgba(217, 45, 32, 0.22);
        --svg-rod-overload-border: #d92d20;
        --svg-node-fill: rgba(255, 255, 255, 0.60);
        --svg-node-border: rgba(0, 0, 0, 0.16);
        --svg-on-node: #111113;
        --svg-force-load: #111113;
        --svg-dimension: #6e6e73;
        --svg-support-hatch: #6e6e73;
        --svg-epure-axis: #111113;
        --svg-epure-guide: #6e6e73;
        --svg-epure-stroke: #111113;
        --svg-epure-hatch: rgba(17, 17, 19, 0.75);
        --svg-epure-fill: rgba(17, 17, 19, 0.05);
        --svg-epure-label: #111113;
      }
      body { background: #ffffff; margin: 0; }
      .container { border: none; border-radius: 0; padding: 12px; max-width: none; }
      .report-toolbar, .epure-controls { display: none !important; }
      * { -webkit-print-color-adjust: exact; print-color-adjust: exact; }
    }
        """.trimIndent(),
    )
}

private fun appendReportScript(sb: StringBuilder) {
    sb.appendLine("  <script>")
    sb.appendLine(
        """
    (function () {
      var root = document.documentElement;
      var themeBtn = document.getElementById('toggle-theme');
      var sciBtn = document.getElementById('toggle-sci');
      var printBtn = document.getElementById('btn-print');

      function updateThemeButton() {
        if (!themeBtn) return;
        themeBtn.textContent = root.dataset.theme === 'dark' ? 'Светлая тема' : 'Тёмная тема';
      }

      if (themeBtn) {
        themeBtn.addEventListener('click', function () {
          root.dataset.theme = root.dataset.theme === 'dark' ? 'light' : 'dark';
          updateThemeButton();
        });
      }

      if (sciBtn) {
        sciBtn.addEventListener('click', function () {
          var nextOn = root.dataset.sci !== 'on';
          root.dataset.sci = nextOn ? 'on' : 'off';
          sciBtn.setAttribute('aria-pressed', nextOn ? 'true' : 'false');
          var nodes = document.querySelectorAll('.num[data-plain][data-sci]');
          for (var i = 0; i < nodes.length; i++) {
            var el = nodes[i];
            var suffix = el.getAttribute('data-suffix') || '';
            el.textContent = (nextOn ? el.getAttribute('data-sci') : el.getAttribute('data-plain')) + suffix;
          }
        });
      }

      function updatePrintMeta() {
        var now = new Date();
        var pad = function (n) { return n < 10 ? '0' + n : String(n); };
        var dateStr = pad(now.getDate()) + '.' + pad(now.getMonth() + 1) + '.' + now.getFullYear() + ', ' + pad(now.getHours()) + ':' + pad(now.getMinutes());
        var rawPath = window.location.pathname || '';
        var fileName = rawPath.split('/').pop() || '';
        try { fileName = decodeURIComponent(fileName); } catch (e) {}
        root.style.setProperty('--print-date', '"' + dateStr + '"');
        root.style.setProperty('--print-file', '"' + fileName.replace(/\\/g, '\\\\').replace(/"/g, '\\"') + '"');
      }

      updatePrintMeta();
      window.addEventListener('beforeprint', updatePrintMeta);

      if (printBtn) {
        printBtn.addEventListener('click', function () {
          updatePrintMeta();
          window.print();
        });
      }

      var svg = document.getElementById('report-svg');
      var filterButtons = document.querySelectorAll('[data-epure-filter]');
      if (svg && filterButtons.length > 0) {
        var width = svg.getAttribute('data-width');
        var fullHeight = svg.getAttribute('data-full-height');
        var singleHeight = svg.getAttribute('data-single-height');
        var bandSpacing = parseFloat(svg.getAttribute('data-band-spacing') || '0');
        var guideBottomFull = svg.getAttribute('data-guide-bottom-full');
        var guideBottomSingle = svg.getAttribute('data-guide-bottom-single');
        var bgRects = svg.querySelectorAll('.svg-bg-rect');
        var guideLines = svg.querySelectorAll('.svg-guide-line');
        var epureBands = svg.querySelectorAll('[data-epure]');

        function applyEpureFilter(mode) {
          var isAll = mode === 'all';
          var targetHeight = isAll ? fullHeight : singleHeight;
          var targetGuideBottom = isAll ? guideBottomFull : guideBottomSingle;

          svg.setAttribute('viewBox', '0 0 ' + width + ' ' + targetHeight);
          for (var r = 0; r < bgRects.length; r++) {
            bgRects[r].setAttribute('height', targetHeight);
          }
          for (var g = 0; g < guideLines.length; g++) {
            guideLines[g].setAttribute('y2', targetGuideBottom);
          }
          for (var b = 0; b < epureBands.length; b++) {
            var band = epureBands[b];
            var bandKey = band.getAttribute('data-epure');
            var bandIndex = parseInt(band.getAttribute('data-band-index') || '0', 10);
            if (isAll) {
              band.style.display = '';
              band.removeAttribute('transform');
            } else if (bandKey === mode) {
              band.style.display = '';
              var dy = -bandIndex * bandSpacing;
              band.setAttribute('transform', dy === 0 ? '' : 'translate(0 ' + dy + ')');
            } else {
              band.style.display = 'none';
            }
          }
          for (var f = 0; f < filterButtons.length; f++) {
            var btn = filterButtons[f];
            var active = btn.getAttribute('data-epure-filter') === mode;
            btn.classList.toggle('active', active);
            btn.setAttribute('aria-pressed', active ? 'true' : 'false');
          }
        }

        for (var i = 0; i < filterButtons.length; i++) {
          filterButtons[i].addEventListener('click', function () {
            applyEpureFilter(this.getAttribute('data-epure-filter'));
          });
        }
      }
    })();
        """.trimIndent(),
    )
    sb.appendLine("  </script>")
}

private fun formatSupportsSummary(fixedNodes: Set<Int>): String = if (fixedNodes.isEmpty()) {
    "Опоры: нет"
} else {
    "Опоры в узлах: ${fixedNodes.sorted().joinToString(", ") { "${it + 1}" }}"
}

private fun htmlNum(value: Double): String {
    val plain = formatReportNumber(value)
    val sci = formatReportScientificNumber(value)
    return "<span class=\"num\" data-plain=\"$plain\" data-sci=\"$sci\">$plain</span>"
}

private fun formatRow(vararg columns: String): String {
    val widths = intArrayOf(10, 12, 14, 14, 14, 12)
    return columns.mapIndexed { index, col ->
        val width = widths.getOrElse(index) { 12 }
        if (index == 0) col.padEnd(width) else col.padStart(width)
    }.joinToString(" ").trimEnd()
}

internal fun formatReportNumber(value: Double): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    val factor = 1_000L
    val scaledDouble = abs(value) * factor.toDouble()
    if (!scaledDouble.isFinite() || scaledDouble >= (Long.MAX_VALUE / 2).toDouble()) {
        return value.toString()
    }
    val scaled = floor(scaledDouble + 0.5 + REPORT_ROUNDING_EPS).toLong()
    if (scaled == 0L) return "0"
    val sign = if (value < 0.0) "-" else ""
    val integerPart = scaled / factor
    val fractionalPart = (scaled % factor)
        .toString()
        .padStart(3, '0')
        .trimEnd('0')
    return if (fractionalPart.isEmpty()) {
        "$sign$integerPart"
    } else {
        "$sign$integerPart.$fractionalPart"
    }
}

internal fun formatReportScientificNumber(value: Double): String {
    if (value.isNaN()) return "NaN"
    if (value.isInfinite()) return if (value > 0) "∞" else "-∞"
    val absValue = abs(value)
    if (absValue <= REPORT_SCI_ZERO_EPS) return "0"

    if (absValue >= REPORT_SCI_LOWER_BOUND && absValue < REPORT_SCI_UPPER_BOUND) {
        val factor = 1_000L
        val scaledDouble = absValue * factor.toDouble()
        val scaled = floor(scaledDouble + 0.5 + REPORT_ROUNDING_EPS).toLong()
        if (scaled < REPORT_SCI_UPPER_BOUND.toLong() * factor) {
            return formatReportNumber(value)
        }
    }

    val sign = if (value < 0.0) "-" else ""
    var exponent = floor(log10(absValue)).toInt()
    var mantissa = scaleReportByPowerOfTen(absValue, -exponent)
    while (mantissa >= 10.0) {
        mantissa /= 10.0
        exponent++
    }
    while (mantissa < 1.0) {
        mantissa *= 10.0
        exponent--
    }

    val mantissaDecimals = REPORT_SCI_DIGITS - 1
    val factor = 10.0.pow(mantissaDecimals).toLong()
    val scaledDouble = mantissa * factor.toDouble()
    if (!scaledDouble.isFinite() || scaledDouble >= (Long.MAX_VALUE / 2).toDouble()) {
        return value.toString()
    }
    var scaled = floor(scaledDouble + 0.5 + REPORT_ROUNDING_EPS).toLong()
    if (scaled >= 10L * factor) {
        scaled /= 10L
        exponent++
    }

    if (exponent in REPORT_SCI_LOWER_EXP until REPORT_SCI_UPPER_EXP) {
        val normalized = (scaled.toDouble() / factor.toDouble()) * 10.0.pow(exponent)
        return formatReportNumber(if (value < 0.0) -normalized else normalized)
    }

    val integerPart = scaled / factor
    val fractionalPart = (scaled % factor)
        .toString()
        .padStart(mantissaDecimals, '0')
        .trimEnd('0')
    val mantissaText = if (fractionalPart.isEmpty()) "$integerPart" else "$integerPart.$fractionalPart"
    return "${sign}${mantissaText}E$exponent"
}

private fun scaleReportByPowerOfTen(value: Double, power: Int): Double = when {
    power > REPORT_SUBNORMAL_THRESHOLD -> (value * REPORT_SUBNORMAL_FACTOR) * 10.0.pow(power - REPORT_SUBNORMAL_STEP)
    power < -REPORT_SUBNORMAL_THRESHOLD -> (value / REPORT_SUBNORMAL_FACTOR) * 10.0.pow(power + REPORT_SUBNORMAL_STEP)
    else -> value * 10.0.pow(power)
}

private fun escapeHtml(text: String): String = text
    .replace("&", "&amp;")
    .replace("<", "&lt;")
    .replace(">", "&gt;")
    .replace("\"", "&quot;")

private fun escapeCssString(text: String): String = text
    .replace("\\", "\\\\")
    .replace("\"", "\\\"")
    .replace("\n", " ")
    .replace("\r", "")
