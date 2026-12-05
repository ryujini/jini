package com.jinisoft.jiniscraper.fichier

import com.jinisoft.jiniscraper.core.PageContent
import com.jinisoft.jiniscraper.core.UrlTools
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.jsoup.nodes.TextNode

/**
 * 상세 페이지 하나에서 `1fichier` 주소와, 1fichier 로 이어지는 경유 페이지 주소를 뽑습니다.
 *
 * 이 사이트는 `Link Download` 접힌 영역(`div.secure-data[data-payload]`, Base64)마다
 * **코드·지역 제목**(`CUSA57767 – USA`, `PPSA16817 – USA`)과 **버전 설명**(`Game + Update 1.01 (7.00+) :`),
 * 그리고 **지원 언어**(`Voice : …`, `Screen Languages : …`, `Languages : …`, `Subtitles : …`)를 함께 적어 둡니다.
 * 그래서 접힌 영역을 **그 자리에서** 풀어 문단 순서를 그대로 따라가며
 *
 * 1. 제목 문단을 만나면 새 묶음을 열고,
 * 2. 링크마다 바로 앞 버전 설명을 이름으로,
 * 3. 같은 묶음의 언어 줄을 지원 언어로 붙입니다.
 *
 * 광고 배너, 가이드/도구 링크(`guide-download-game`), SNS 링크는 넣지 않습니다.
 *
 * v1.0.9: 지원 언어(`Languages`·`Subtitles`·`Voice`·`Screen Languages`)를 놓치던 경우를 보강했습니다.
 * - 표는 **행마다 라벨을 다시 찾습니다**. 첫 행에서 고정한 열만 보지 않으므로, 행마다 열 위치가
 *   달라도(`Languages` → `Subtitles`) 값을 잡습니다.
 * - `Languages:` 처럼 **콜론이 붙은 셀**, **한 셀에 `Languages: English` 처럼 라벨과 값이 같이**
 *   적힌 경우, 라벨만 있는 셀 뒤의 값을 모두 잡습니다.
 * - 한 문단 안에서 `<br>` 로 줄바꿈된 `Voice: …`, `Screen Languages: …`, `Subtitles: …`,
 *   `Languages: …` 를 **줄 단위로 쪼개 모두** 잡고, 링크가 섞인 문단에서도 언어 줄을 뽑습니다.
 * - 글이 알려 준 지원 언어는 모두 [Result.languages] 에 담아 화면의 `item.languages` 로 넘깁니다.
 */
object DetailExtractor {

    /** 경유 페이지로 넘길 때 함께 들고 갈 문맥(묶음 제목·버전 설명). */
    data class Seed(
        val url: String,
        val heading: String = "",
        val label: String = "",
    )

    data class Result(
        val links: List<FichierLink> = emptyList(),
        val seeds: List<Seed> = emptyList(),
        /** 글 전체에 해당하는 지원 언어(Languages·Subtitles·Voice·Screen Languages 등). */
        val languages: String = "",
        val payloadCount: Int = 0,
        val anchorCount: Int = 0,
    ) {
        /** 따라가 볼 경유 페이지 주소만. */
        val intermediates: List<String> get() = seeds.map { it.url }
    }

    private val PLAIN_URL = Regex("""https?://[^\s"'<>\\]+""", RegexOption.IGNORE_CASE)
    private val ENTITY_AMP = Regex("&amp;", RegexOption.IGNORE_CASE)

    /** `CUSA57767 – USA`, `PPSA08330 - EUR` 같은 코드·지역 제목. */
    private val CODE_HEADING = Regex(
        """^([A-Z]{4}\d{5})\s*[–—\-~]\s*([A-Za-z][A-Za-z ()/]{0,20})$""",
    )
    private val CODE_ONLY = Regex(
        """^([A-Z]{4}\d{5})(?:\s*[\(\[]\s*([A-Za-z][A-Za-z ()/]{0,20})\s*[\)\]])?$""",
    )
    private val REGION_LINE = Regex("""^REGION\s*:\s*([A-Za-z ]{2,20})$""", RegexOption.IGNORE_CASE)

    /**
     * 지원 언어 라벨 — `Languages`, `Subtitles`, `Voice`, `Screen Languages`, `Audio (Base Game)`,
     * `Text languages` 등. (v1.0.9: Subtitles·Voice·Screen Languages·Audio 추가)
     */
    private const val LANGUAGE_LABEL_WORDS =
        "(?:screen\\s+languages?|languages?|subtitles?|voices?|audio(?:\\s+languages?)?|text(?:\\s+languages?)?|langues?)"

    /** `Languages: English, French` 처럼 **라벨과 값이 한 줄에** 있는 경우. */
    private val INLINE_LANGUAGE = Regex(
        """^\s*($LANGUAGE_LABEL_WORDS)\b[^:]{0,40}:\s*(.*)$""",
        RegexOption.IGNORE_CASE,
    )

    /**
     * 줄 가운데에 라벨이 섞여 있는 경우(`1File Subtitles: Italian`).
     * 링크 글자 뒤에 이어 적힌 언어 줄을 놓치지 않습니다.
     */
    private val INLINE_LANGUAGE_ANY = Regex(
        """($LANGUAGE_LABEL_WORDS)\b[^:]{0,40}:\s*([^:]*)$""",
        RegexOption.IGNORE_CASE,
    )

    /** 라벨만 있는 줄(`Languages`, `Subtitles:`, `Audio (Base Game)`). */
    private val BARE_LANGUAGE = Regex(
        """^\s*($LANGUAGE_LABEL_WORDS)(?:\s*\([^)]{0,40}\))?\s*:?\s*$""",
        RegexOption.IGNORE_CASE,
    )

    /** 링크 자체 이름이 아니라 미러 이름일 뿐인 글자들. */
    private val MIRROR_LABELS = setOf(
        "akia", "akiafile", "1file", "1fichier", "1 fichier", "filek", "rootz", "data",
        "viki", "download", "downloads", "dl", "mirror", "here", "link", "links", "get",
        "click", "다운로드",
    )

    /**
     * 문단(블록) 요소 — 이 안에 또 다른 블록이 없을 때만 그 블록을 읽습니다.
     * v1.0.9: `span`·`font` 처럼 목록에 없던 요소에만 적힌 글도 읽히도록, 읽는 기준을
     * "텍스트 태그 목록"에서 "안에 다른 문단이 없는 요소"로 넓혔습니다.
     */
    private val BLOCK_TAGS = setOf(
        "p", "div", "li", "td", "th", "tr", "tbody", "thead", "tfoot", "table", "ul", "ol", "dl",
        "dd", "dt", "h1", "h2", "h3", "h4", "h5", "h6", "section", "article", "header", "footer",
        "aside", "main", "nav", "form", "fieldset", "figure", "figcaption", "blockquote", "pre",
        "caption", "details", "summary", "address", "body", "html",
    )
    private val BLOCK_SELECTOR = BLOCK_TAGS.joinToString(",")

    /** 글자가 아닌 요소 — 스스로는 읽지 않지만, 안에 든 문단은 읽습니다. */
    private val NON_TEXT_TAGS = setOf(
        "a", "br", "img", "hr", "input", "meta", "link", "source", "track", "wbr",
        "picture", "video", "audio", "object", "embed", "map", "area", "button",
    )

    /** 이 요소 안은 아예 읽지 않습니다(스크립트·스타일·머리말 등). */
    private val SKIP_SUBTREE_TAGS = setOf(
        "script", "style", "noscript", "head", "title", "template", "svg", "canvas", "iframe",
        "select", "option", "textarea",
    )

    fun extract(page: PageContent): Result {
        val base = page.finalUrl.ifBlank { "https://" + (FichierLinks.hostOf(page.finalUrl)) }
        val links = LinkedHashMap<String, FichierLink>()
        val seeds = LinkedHashMap<String, Seed>()
        val pageLanguages = LinkedHashSet<String>()
        val allLanguages = LinkedHashSet<String>()
        var payloadCount = 0
        var anchorCount = 0

        val html = page.html
        val doc = html?.takeIf { it.isNotBlank() }
            ?.let { runCatching { Jsoup.parse(it, base) }.getOrNull() }
        if (!html.isNullOrBlank()) {
            if (doc != null) {
                // 접힌 다운로드 영역(Base64)을 그 자리에서 풀어, 본문과 순서를 맞춰 읽습니다.
                doc.select("[data-payload]").forEach { element ->
                    val decoded = SecurePayload.decode(element.attr("data-payload"))
                    if (decoded != null) {
                        payloadCount++
                        runCatching { element.html(decoded) }
                    }
                }
                // 구조가 달라 문서에서 못 찾은 접힌 영역은 따로 풀어 읽습니다.
                if (payloadCount == 0) {
                    SecurePayload.fragments(html).forEach { fragment ->
                        payloadCount++
                        runCatching { Jsoup.parse(fragment, base) }.getOrNull()?.let { fragmentDoc ->
                            anchorCount += scan(fragmentDoc, links, seeds, pageLanguages, allLanguages)
                        }
                    }
                }
                anchorCount += scan(doc, links, seeds, pageLanguages, allLanguages)
                tableLanguages(doc).forEach { line ->
                    pageLanguages += line
                    allLanguages += line
                }

                // 스크립트·JSON 안에만 적힌 주소까지 마저 줍습니다(이름·묶음은 없음).
                PLAIN_URL.findAll(html).forEach { match ->
                    val url = cleanUrl(match.value)
                    if (url.startsWith("http", ignoreCase = true)) {
                        addFichier(links, url, label = "", group = "", languages = "")
                        if (FichierLinks.isIntermediate(url)) seeds.putIfAbsent(url, Seed(url))
                        anchorCount++
                    }
                }
            }
        }

        // 동적(WebView)으로 읽은 경우: 렌더링된 링크 목록.
        page.links?.forEach { link ->
            val url = cleanUrl(link.url)
            if (url.startsWith("http", ignoreCase = true)) {
                addFichier(links, url, label = normalize(link.text), group = "", languages = "")
                if (FichierLinks.isIntermediate(url)) seeds.putIfAbsent(url, Seed(url))
                anchorCount++
            }
        }

        val languages = allLanguages.joinToString("\n")
        val resultLinks = links.values.map { link ->
            if (link.languages.isBlank() && pageLanguages.isNotEmpty() && link.group.isBlank()) {
                link.copy(languages = pageLanguages.joinToString("\n"))
            } else {
                link
            }
        }
        return Result(
            links = resultLinks,
            seeds = seeds.values.toList(),
            languages = languages,
            payloadCount = payloadCount,
            anchorCount = anchorCount,
        )
    }

    /** HTML 문자열만 있을 때(테스트·경유 페이지) 바로 뽑습니다. */
    fun extractFromHtml(html: String, baseUrl: String): Result =
        extract(PageContent(finalUrl = baseUrl, html = html))

    // ── 본문 읽기 ─────────────────────────────────────────────────────────

    /** 한 묶음(코드·지역 제목)에 속한 링크·언어를 모으는 그릇. */
    private class Section(val heading: String) {
        val languages = LinkedHashSet<String>()
        val linkUrls = ArrayList<String>()
        val seedUrls = ArrayList<String>()
    }

    /**
     * 문서를 문단 순서대로 훑어 링크·경유 페이지·언어를 모읍니다.
     *
     * @return 확인한 링크(anchor) 수
     */
    private fun scan(
        doc: Document,
        links: MutableMap<String, FichierLink>,
        seeds: MutableMap<String, Seed>,
        pageLanguages: MutableSet<String>,
        allLanguages: MutableSet<String>,
    ): Int {
        var anchors = 0
        val sections = ArrayList<Section>()
        var section = Section("").also { sections += it }

        for (element in doc.getAllElements()) {
            if (!isReadableBlock(element)) continue
            val lines = textLines(element)
            if (lines.isEmpty()) continue

            // v1.0.9: 링크가 섞인 문단에서도 언어 줄을 놓치지 않도록 먼저 뽑습니다.
            val languageLines = languageLinesOf(lines)
            val bodyLines = if (languageLines.isEmpty()) lines else lines.filterNot { isLanguageLine(it) }
            val text = normalize(bodyLines.joinToString(" "))

            val heading = if (languageLines.isEmpty()) headingOf(text) else null
            if (heading != null) {
                section = Section(heading).also { sections += it }
                continue
            }

            if (languageLines.isNotEmpty()) {
                for (line in languageLines) {
                    section.languages += line
                    allLanguages += line
                    // 제목(묶음) 밖에 적힌 언어만 글 전체 언어로 봅니다.
                    if (section.heading.isBlank()) pageLanguages += line
                }
            }

            val anchorElements = element.select("a[href]")
            if (anchorElements.isEmpty()) continue

            val label = labelFor(element, text)
            anchorElements.forEach { anchor ->
                val href = anchor.attr("href").trim()
                if (!href.startsWith("http", ignoreCase = true) && !href.startsWith("//")) return@forEach
                val raw = if (href.startsWith("//")) "https:$href" else href
                val url = cleanUrl(raw)
                if (!url.startsWith("http", ignoreCase = true)) return@forEach
                anchors++

                val own = normalize(anchor.text())
                val linkLabel = label.ifBlank { if (looksLikeUrl(own)) "" else own }
                if (addFichier(links, url, linkLabel, section.heading, "")) {
                    section.linkUrls += url
                }
                if (FichierLinks.isIntermediate(url) && !isGuideLabel(linkLabel)) {
                    val seed = Seed(url, section.heading, linkLabel)
                    seeds.putIfAbsent(url, seed)
                    section.seedUrls += url
                }
            }
        }

        // 언어 줄이 링크 뒤에 오는 경우가 많아, 묶음이 끝난 뒤에 붙입니다.
        for (part in sections) {
            val languages = part.languages.joinToString("\n")
            if (languages.isBlank()) continue
            for (url in part.linkUrls) {
                val link = links[url] ?: continue
                if (link.languages.isBlank()) links[url] = link.copy(languages = languages)
            }
        }
        return anchors
    }

    /**
     * 읽어야 할 문단(블록)인가.
     *
     * 안에 또 다른 블록(`p`·`div`·`td` …)이 있으면 그 블록이 따로 읽히므로 겹쳐 읽지 않습니다.
     * v1.0.9 부터는 목록에 없던 요소라도 안에 다른 블록이 없으면 글을 읽습니다.
     */
    private fun isReadableBlock(element: Element): Boolean {
        if (element.tagName() in NON_TEXT_TAGS) return false
        if (element.tagName() in SKIP_SUBTREE_TAGS) return false
        if (element.parents().any { it.tagName() in SKIP_SUBTREE_TAGS }) return false
        if (element.children().any { it.selectFirst(BLOCK_SELECTOR) != null }) return false
        return element.text().isNotBlank()
    }

    /** 요소의 글을 `<br>` 기준으로 줄 단위로 나눕니다. */
    private fun textLines(element: Element): List<String> {
        val lines = ArrayList<String>()
        val buffer = StringBuilder()
        fun flush() {
            val line = normalize(buffer.toString())
            if (line.isNotEmpty()) lines += line
            buffer.setLength(0)
        }
        element.childNodes().forEach { node ->
            when (node) {
                is TextNode -> buffer.append(node.text())
                is Element -> if (node.normalName() == "br") {
                    flush()
                } else {
                    buffer.append(' ').append(node.text()).append(' ')
                }
                else -> Unit
            }
        }
        flush()
        return lines
    }

    /**
     * 한 문단의 줄들에서 지원 언어 줄을 모두 뽑습니다.
     *
     * `Voice: …`, `Screen Languages: …`, `Subtitles: …`, `Languages: …` 가 `<br>` 로 나뉘어
     * 있으면 줄마다 하나씩 담고, `Languages` 라벨만 있는 줄은 다음 줄을 값으로 씁니다.
     */
    private fun languageLinesOf(lines: List<String>): List<String> {
        val out = ArrayList<String>()
        var index = 0
        while (index < lines.size) {
            val line = lines[index].trim()
            val inline = INLINE_LANGUAGE.matchEntire(line)
            if (inline != null) {
                val label = displayLabel(inline.groupValues[1])
                val value = normalizeLanguageValue(inline.groupValues[2])
                if (value.isNotEmpty() && !looksLikeUrl(value)) {
                    out += "$label: $value"
                } else {
                    val next = lines.getOrNull(index + 1)?.trim()
                    if (next != null && isLanguageValueLine(next)) {
                        out += "$label: " + normalizeLanguageValue(next)
                        index++
                    }
                }
                index++
                continue
            }
            val bare = BARE_LANGUAGE.matchEntire(line)
            if (bare != null) {
                val label = displayLabel(bare.groupValues[1])
                val next = lines.getOrNull(index + 1)?.trim()
                if (next != null && isLanguageValueLine(next)) {
                    out += "$label: " + normalizeLanguageValue(next)
                    index++
                }
                index++
                continue
            }
            // 줄 가운데에 라벨이 섞인 경우(`1File Subtitles: Italian`).
            val anywhere = INLINE_LANGUAGE_ANY.findAll(line).toList()
            if (anywhere.isNotEmpty()) {
                anywhere.forEach { match ->
                    val label = displayLabel(match.groupValues[1])
                    val value = normalizeLanguageValue(match.groupValues[2])
                    if (value.isNotBlank() && !looksLikeUrl(value)) out += "$label: $value"
                }
            }
            index++
        }
        return out
    }

    /** 라벨 줄인지(값이 비어 있어도). */
    private fun isLanguageLine(line: String): Boolean {
        val text = line.trim()
        if (INLINE_LANGUAGE.matchEntire(text) != null) return true
        if (BARE_LANGUAGE.matchEntire(text) != null) return true
        return INLINE_LANGUAGE_ANY.containsMatchIn(text)
    }

    /** 라벨 없이 값만 있는 줄이 지원 언어 값으로 보이는지. */
    private fun isLanguageValueLine(line: String): Boolean {
        if (isLanguageLine(line)) return false
        return looksLikeLanguageValue(line)
    }

    /** 1fichier 주소면 목록에 넣고 true. */
    private fun addFichier(
        links: MutableMap<String, FichierLink>,
        url: String,
        label: String,
        group: String,
        languages: String,
    ): Boolean {
        val fichier = FichierLinks.normalizeFichier(url) ?: return false
        val existing = links[fichier]
        links[fichier] = when {
            existing == null -> FichierLink(fichier, label, group = group, languages = languages)
            else -> existing.copy(
                label = existing.label.ifBlank { label },
                group = existing.group.ifBlank { group },
                languages = existing.languages.ifBlank { languages },
            )
        }
        return true
    }

    /** 코드·지역 제목 문단이면 다듬은 제목(`CUSA57767 – USA`)을 돌려줍니다. */
    fun headingOf(text: String): String? {
        val trimmed = normalize(text)
        CODE_HEADING.matchEntire(trimmed)?.let { match ->
            val code = match.groupValues[1]
            val region = match.groupValues[2].trim().trim('(', ')').uppercase()
            if (region.isNotEmpty()) return "$code – $region"
        }
        CODE_ONLY.matchEntire(trimmed)?.let { match ->
            val code = match.groupValues[1]
            val region = match.groupValues[2].trim().uppercase()
            return if (region.isEmpty()) code else "$code – $region"
        }
        REGION_LINE.matchEntire(trimmed)?.let { match ->
            val region = match.groupValues[1].trim().uppercase()
            if (region.isNotEmpty()) return "REGION: $region"
        }
        return null
    }

    /**
     * 링크 이름. `1File`·`Akia` 처럼 미러 이름뿐이면 같은 문단 앞부분(`Game + Update 1.01 (7.00+)`)을
     * 이름으로 씁니다. [text] 는 언어 줄을 뺀 문단 글입니다.
     */
    private fun labelFor(block: Element, text: String): String {
        val firstAnchor = block.selectFirst("a[href]")
        val own = normalize(firstAnchor?.text().orEmpty())
        val cleaned = cleanLabel(text)
        val prefix = if (cleaned.contains(':')) cleanLabel(cleaned.substringBefore(':')) else ""
        val prefixUsable = prefix.length in 2..160 && !looksLikeUrl(prefix)
        if (prefixUsable) return prefix

        val ownGeneric = own.isEmpty() || own.length <= 3 ||
            own.lowercase() in MIRROR_LABELS || looksLikeUrl(own)
        if (!ownGeneric) return own
        if (looksLikeUrl(own)) return ""

        val rest = cleanLabel(cleaned.replace(own, ""))
        return if (rest.length in 2..160 && !looksLikeUrl(rest)) rest else own
    }

    private fun looksLikeUrl(text: String): Boolean =
        text.contains("http", ignoreCase = true) || text.contains("://") ||
            Regex("""^[\w.-]+\.[a-z]{2,}(/|$)""", RegexOption.IGNORE_CASE).containsMatchIn(text.trim())

    /** 안내(가이드)·도구 링크는 경유 페이지로 따라가지 않습니다. */
    private fun isGuideLabel(text: String): Boolean {
        val lower = text.lowercase()
        return lower.contains("guide") || lower.contains("tutorial") || lower.contains("tool download")
    }

    /**
     * 표에서 지원 언어를 뽑습니다.
     *
     * v1.0.9: 첫 행에서 고정한 열만 보지 않고 **행마다 라벨을 다시 찾습니다**. 그래서 같은 표에서
     * `Languages` 줄과 `Subtitles` 줄이 서로 다른 열에 있어도, `Languages:` 처럼 콜론이 붙어 있어도,
     * 한 셀에 `Languages: English, French` 처럼 라벨과 값이 같이 적혀 있어도 값을 잡습니다.
     * 라벨 없이 값만 있는 행은 첫 행에서 찾은 열 위치로 읽습니다.
     */
    private fun tableLanguages(doc: Document): List<String> {
        val found = ArrayList<Pair<String, String>>() // 라벨 to 값
        for (table in doc.select("table")) {
            var column = -1
            // 라벨로만 된 머리 행에서 기억해 둔 (열 위치, 라벨) — 다음 행들이 값만 있을 때 씁니다.
            var header = emptyList<Pair<Int, String>>()
            for (row in table.select("tr")) {
                val cellTexts = row.select("td, th").map { textLines(it).joinToString("\n") }
                val flat = cellTexts.map { normalize(it) }
                if (column < 0) column = flat.indexOfFirst { isLanguageLabelText(it) }

                val labelled = rowLanguagePairs(cellTexts)
                if (labelled.isNotEmpty()) {
                    found += labelled
                    continue
                }

                // 라벨로만 된 머리 행이면 열 위치를 기억해 둡니다.
                val labels = flat.mapIndexedNotNull { index, text ->
                    languageLabelOf(text)?.let { index to it }
                }
                if (labels.isNotEmpty() && (labels.size >= 2 || flat.count { it.isNotBlank() } == 1)) {
                    header = labels
                    continue
                }

                // 라벨이 없는 행: 머리 행에서 찾은 열의 값을 씁니다.
                if (header.isNotEmpty()) {
                    for ((index, label) in header) {
                        val value = flat.getOrNull(index)?.takeIf { it.isNotBlank() && !isLanguageLabelText(it) }
                            ?: flat.getOrNull(index + 1)?.takeIf { it.isNotBlank() && !isLanguageLabelText(it) }
                        if (value != null && looksLikeLanguageValue(value)) found += label to value
                    }
                    continue
                }
                if (column < 0) continue

                val after = flat.drop(column + 1).filter { it.isNotBlank() && !isLanguageLabelText(it) }
                val value = after.firstOrNull()
                    ?: flat.getOrNull(column)?.takeIf { it.isNotBlank() && !isLanguageLabelText(it) }
                if (value != null && looksLikeLanguageValue(value)) {
                    found += "Languages" to value
                }
            }
        }
        // 같은 라벨 안에서 다른 줄에 이미 들어 있는 짧은 값만 두 번 적지 않습니다.
        // (라벨이 다르면(`Voice: English` 와 `Languages: English, French`) 둘 다 남깁니다.)
        val kept = found.filter { (label, value) ->
            found.none { (otherLabel, other) ->
                otherLabel == label && other !== value &&
                    other.length > value.length && other.contains(value, true)
            }
        }
        val seen = LinkedHashSet<String>()
        return kept.mapNotNull { (label, value) ->
            val line = "$label: " + normalizeLanguageValue(value)
            if (line.isBlank() || !seen.add(line.lowercase())) null else line
        }
    }

    /**
     * 표 한 행에서 (라벨, 값) 쌍을 모두 뽑습니다.
     *
     * 셀 안의 `<br>` 줄까지 펼쳐, 라벨이 나오면 그 뒤에 이어지는 값 셀들을 모읍니다.
     * 다음 라벨을 만나면 거기서 끊습니다.
     */
    private fun rowLanguagePairs(cellTexts: List<String>): List<Pair<String, String>> {
        val segments = ArrayList<String>()
        cellTexts.forEach { cell ->
            cell.split('\n').map { it.trim() }.filter { it.isNotEmpty() }.forEach { segments += it }
        }
        val out = ArrayList<Pair<String, String>>()
        val gathered = ArrayList<String>()
        var pending: String? = null

        fun flush() {
            val label = pending
            if (label != null) {
                val value = normalizeLanguageValue(gathered.joinToString(", "))
                if (value.isNotBlank() && looksLikeLanguageValue(value)) out += label to value
            }
            pending = null
            gathered.clear()
        }

        for (line in segments) {
            val inline = INLINE_LANGUAGE.matchEntire(line)
            if (inline != null) {
                flush()
                val label = displayLabel(inline.groupValues[1])
                val value = normalizeLanguageValue(inline.groupValues[2])
                if (value.isNotBlank() && !looksLikeUrl(value)) out += label to value else pending = label
                continue
            }
            val bare = BARE_LANGUAGE.matchEntire(line)
            if (bare != null) {
                flush()
                pending = displayLabel(bare.groupValues[1])
                continue
            }
            if (pending != null && looksLikeLanguageValue(line)) gathered += line
        }
        flush()
        return out
    }

    /** 표의 머리·라벨 칸인지(`Language`, `Languages:`, `Screen Languages`). */
    private fun isLanguageLabelText(text: String): Boolean = languageLabelOf(text) != null

    /** 라벨 칸이면 보여 줄 라벨 이름을, 아니면 null. */
    private fun languageLabelOf(text: String): String? {
        val trimmed = normalize(text)
        BARE_LANGUAGE.matchEntire(trimmed)?.let { return displayLabel(it.groupValues[1]) }
        INLINE_LANGUAGE.matchEntire(trimmed)?.let { match ->
            if (match.groupValues[2].isBlank()) return displayLabel(match.groupValues[1])
        }
        return null
    }

    /** 라벨을 화면에 보여 줄 이름으로 다듬습니다. */
    private fun displayLabel(raw: String): String {
        val head = Regex("""^($LANGUAGE_LABEL_WORDS)""", RegexOption.IGNORE_CASE)
            .find(normalize(raw))?.groupValues?.get(1) ?: return "Languages"
        return when {
            head.lowercase().startsWith("screen") -> "Screen Languages"
            head.lowercase().startsWith("subtitle") -> "Subtitles"
            head.lowercase().startsWith("voice") -> "Voice"
            head.lowercase().startsWith("audio") -> "Audio"
            head.lowercase().startsWith("text") -> "Text"
            head.lowercase().startsWith("langue") -> "Langues"
            else -> "Languages"
        }
    }

    /** 표의 LANGUAGE 옆 값이 정말 언어 목록인지 가려내는 데 쓰는 이름·코드들. */
    private val LANGUAGE_NAMES = listOf(
        "english", "korean", "japanese", "french", "german", "spanish", "italian",
        "portuguese", "russian", "chinese", "arabic", "polish", "greek", "turkish",
        "dutch", "czech", "hungarian", "croatian", "thai", "vietnamese", "multi",
        "eng", "jpn", "kor", "fra", "fre", "deu", "ger", "spa", "ita", "por", "rus",
        "chi", "zho", "ara", "pol", "nld", "dut", "swe", "nor", "dan", "fin", "ces",
        "cze", "hun", "ron", "rum", "ukr", "tha", "vie", "ind", "msa", "may", "ell",
        "gre", "bul", "hrv", "srp", "slk", "slo", "heb", "hin", "ben", "tam", "tel",
        "cat", "glg", "isl", "lav", "lit", "est", "slv", "fil", "tgl",
    )

    /** 지원 언어 값으로 볼 만한 글인지. */
    private fun looksLikeLanguageValue(text: String): Boolean {
        val value = normalizeLanguageValue(text)
        if (value.length !in 2..300) return false
        if (value.contains("http", ignoreCase = true)) return false
        return LANGUAGE_NAMES.any { value.contains(it, ignoreCase = true) }
    }

    private fun normalizeLanguage(text: String): String =
        normalize(text)
            .replace(Regex("\\s+:"), ":")
            .replace(Regex("\\s+"), " ")
            .trim()

    /** `English, French.` 처럼 끝에 붙은 쉼표·마침표를 털어 냅니다. */
    private fun normalizeLanguageValue(text: String): String =
        normalizeLanguage(text).trim(',', ';', ':', '/', '·', '-', '|', ' ').trim()

    private fun normalize(text: String): String =
        text.replace('\u00A0', ' ').replace(Regex("\\s+"), " ").trim()

    private fun cleanLabel(text: String): String =
        normalize(text).trim().trimEnd(':', '-', '–', '—', '|').trim()

    private fun cleanUrl(raw: String): String {
        val decoded = ENTITY_AMP.replace(raw.trim(), "&")
        val resolved = if (decoded.startsWith("//")) "https:$decoded" else decoded
        return UrlTools.unwrap(resolved)
    }
}
