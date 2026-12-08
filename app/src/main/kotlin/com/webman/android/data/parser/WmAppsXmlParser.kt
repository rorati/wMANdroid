package com.webman.android.data.parser

import com.webman.android.model.CatalogNode
import com.webman.android.model.CatalogNodeType
import com.webman.android.ui.i18n.AppLocale
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.jsoup.parser.Parser

/**
 * Parser dinâmico para os XMLs XMBML do console em execução (`webMAN_PT.xml` / `webMAN.xml` e `wm_apps.xml`).
 *
 * Trata peculiaridades reais do XMBML usado pelo webMAN MOD:
 * - Tags vazias `<>...</>` dentro de `<P key="...">`;
 * - Caracteres `&` sem escape em títulos (`PSX & PS2 Covers Pack`), URLs ou descrições;
 * - Crase antes de comentários `` `<!-- ``;
 * - Wrapper views sem `<A>` (ex.: `#seg_tools` → `#seg_tools_items`) desembrulhados sem pasta duplicada;
 * - Folhas de pacote (`<Item class="type:x-xmb/xmlnpsignup" .../>` / `<I class="type:x-xmb/xmlnpsignup" .../>`)
 *   em subviews `#app*_link` com `pkg_src`;
 * - Herança via `include="inc"` em `<T>`;
 * - Agrupamento de terceiros na pasta **Homebrews** preservando itens do webMAN MOD no nível raiz;
 * - Tratamento estrito como dados: descarta `module_action` arbitrários que não sejam pacote/link HTTP(S).
 */
object WmAppsXmlParser {

    data class WebmanMenuRefs(
        val updatePkgNode: CatalogNode? = null,
        val wmAppsXmlPath: String? = null,
        val rootSegmentId: String? = null,
    )

    private val BARE_AMP = Regex("""&(?!amp;|lt;|gt;|quot;|apos;|#\d+;|#x[0-9A-Fa-f]+;)""")
    private val VERSION_EXTRACT = Regex("""\bv?(\d+\.\d+(?:\.\d+)*(?:[a-z])?)\b""", RegexOption.IGNORE_CASE)
    private val SIZE_EXTRACT = Regex("""(\d+(?:[.,]\d+)?\s*(?:KB|MB|GB|B))\b""", RegexOption.IGNORE_CASE)

    internal val allPatterns: List<Regex>
        get() = listOf(BARE_AMP, VERSION_EXTRACT, SIZE_EXTRACT)

    /** Pré-processa XMBML do webMAN MOD para XML válido antes de parsear o DOM. */
    fun preprocessXmbml(raw: String): String {
        if (raw.isBlank()) return ""
        return raw
            .replace("`<!--", "<!--")
            .replace("<>", "<String>")
            .replace("</>", "</String>")
            .replace(BARE_AMP, "&amp;")
    }

    /**
     * Descobre no XML do menu do console (`webMAN_PT.xml` / `webMAN.xml`) o atalho principal
     * de atualização do plugin (`seg_webman_update_link`) e o caminho `wm_apps.xml#seg_apps_items`.
     */
    fun parseWebmanMenuUpdateRefs(rawMenuXml: String): WebmanMenuRefs {
        val normalized = preprocessXmbml(rawMenuXml)
        if (normalized.isBlank()) return WebmanMenuRefs()
        val doc = Jsoup.parse(normalized, "", Parser.xmlParser())
        val viewsById = indexViews(doc)

        var wmAppsPath: String? = null
        var rootSeg: String? = null
        for (q in doc.select("Q[src]")) {
            val src = q.attr("src").trim()
            if (src.contains("wm_apps.xml", ignoreCase = true)) {
                val cleaned = src.removePrefix("xmb://localhost").substringBefore('#')
                if (cleaned.startsWith("/")) wmAppsPath = cleaned
                val frag = src.substringAfter('#', "")
                if (frag.isNotBlank()) rootSeg = frag
                break
            }
        }

        val updateMetaView = viewsById["seg_webman_update"]
        val updateMetaT = updateMetaView?.selectFirst("T[key=wm_update_link]")
        val updateLinkView = viewsById["seg_webman_update_link"]
        val pkgT = updateLinkView?.selectFirst("T[key=webman_update]")
        val pkgSrc = pkgT?.let { tablePair(it, "pkg_src", emptyMap()) }.orEmpty()

        val updateNode = if (pkgSrc.startsWith("http://", true) || pkgSrc.startsWith("https://", true)) {
            val rawTitle = updateMetaT?.let { tablePair(it, "title", emptyMap()) }.orEmpty()
                .ifBlank { "Atualizar o webMAN MOD" }
            val title = SetupFormParser.sanitizeServerText(rawTitle)
            val info = SetupFormParser.sanitizeServerText(
                updateMetaT?.let { tablePair(it, "info", emptyMap()) }.orEmpty(),
            )
            val icon = pkgT?.let { tablePair(it, "prod_pict_path", emptyMap()) }.orEmpty()
                .ifBlank { updateMetaT?.let { tablePair(it, "icon", emptyMap()) }.orEmpty() }
            CatalogNode(
                id = "webman_core_update",
                title = title,
                info = info,
                version = extractVersion(title, pkgSrc),
                sizeText = extractSize(info),
                iconUrl = normalizeIcon(icon),
                type = CatalogNodeType.PACKAGE,
                pkgUrl = pkgSrc,
                isWebmanCore = true,
            )
        } else {
            null
        }

        return WebmanMenuRefs(
            updatePkgNode = updateNode,
            wmAppsXmlPath = wmAppsPath,
            rootSegmentId = rootSeg,
        )
    }

    /**
     * Faz o parse completo a partir de `seg_apps_items` (ou do primeiro `<V>` disponível).
     * Itens do webMAN MOD permanecem na raiz; aplicativos/pastas de terceiros são agrupados
     * em `Homebrews`, preservando ordem e subpastas recebidas.
     */
    fun parse(rawXml: String, rootSegmentId: String = "seg_apps_items"): List<CatalogNode> {
        val normalized = preprocessXmbml(rawXml)
        if (normalized.isBlank()) return emptyList()

        val doc = Jsoup.parse(normalized, "", Parser.xmlParser())
        val viewsById = indexViews(doc)
        if (viewsById.isEmpty()) return emptyList()

        val rootView = viewsById[rootSegmentId] ?: viewsById.values.first()
        val rawNodes = parseView(rootView, viewsById, visited = HashSet())

        val webmanNodes = mutableListOf<CatalogNode>()
        val homebrewNodes = mutableListOf<CatalogNode>()
        for (node in rawNodes) {
            if (node.isWebmanCore) webmanNodes += node else homebrewNodes += node
        }

        if (homebrewNodes.isEmpty()) return webmanNodes
        return webmanNodes + CatalogNode(
            id = "folder_homebrews",
            title = "Homebrews",
            info = AppLocale.tr(
                "Aplicativos e utilitários de terceiros listados no catálogo",
                "Third-party apps and utilities listed in the catalog",
            ),
            type = CatalogNodeType.FOLDER,
            children = homebrewNodes,
            isWebmanCore = false,
        )
    }

    private fun indexViews(doc: org.jsoup.nodes.Document): Map<String, Element> {
        val viewsById = LinkedHashMap<String, Element>()
        for (v in doc.select("V[id]")) {
            val id = v.attr("id").trim()
            if (id.isNotEmpty()) viewsById[id] = v
        }
        return viewsById
    }

    private fun parseView(
        view: Element,
        viewsById: Map<String, Element>,
        visited: MutableSet<String>,
    ): List<CatalogNode> {
        val viewId = view.attr("id").trim()
        if (viewId.isNotEmpty() && !visited.add(viewId)) return emptyList()

        val itemsByKey = LinkedHashMap<String, Element>()
        for (t in view.select("> A > T[key], > T[key]")) {
            val k = t.attr("key").trim()
            if (k.isNotEmpty()) itemsByKey[k] = t
        }

        val queries = view.select("> I > Q, > Q")
        val nodes = mutableListOf<CatalogNode>()
        val consumedKeys = HashSet<String>()

        // View wrapper transparente (ex.: <V id="seg_tools"><I><Q src="#seg_tools_items"/></I></V>)
        if (itemsByKey.isEmpty() && queries.size == 1 && queries[0].attr("attr").isBlank()) {
            val onlySrc = queries[0].attr("src").trim()
            val targetId = onlySrc.removePrefix("#").trim()
            val targetView = if (onlySrc.startsWith("#")) viewsById[targetId] else null
            if (targetView != null) {
                val unwrapped = parseView(targetView, viewsById, visited)
                if (viewId.isNotEmpty()) visited.remove(viewId)
                return unwrapped
            }
        }

        for (q in queries) {
            val attrKey = q.attr("attr").trim()
            val src = q.attr("src").trim()
            val t = if (attrKey.isNotEmpty()) itemsByKey[attrKey]?.also { consumedKeys += attrKey } else null

            val targetSegId = src.removePrefix("#").trim()
            val childView = if (src.startsWith("#") && targetSegId.isNotEmpty()) viewsById[targetSegId] else null

            if (childView != null) {
                val leafTarget = extractLeafPackageOrLinkFromView(childView)
                if (leafTarget != null) {
                    val parentTitle = SetupFormParser.sanitizeServerText(
                        tablePair(t, "title", itemsByKey).ifBlank { leafTarget.titleFallback },
                    )
                    val parentInfo = SetupFormParser.sanitizeServerText(
                        tablePair(t, "info", itemsByKey).ifBlank { leafTarget.infoFallback },
                    )
                    val parentIcon = tablePair(t, "icon", itemsByKey).ifBlank { leafTarget.iconFallback }
                    if (parentTitle.isNotBlank()) {
                        nodes += CatalogNode(
                            id = "${viewId}_${attrKey.ifBlank { targetSegId }}",
                            title = parentTitle,
                            info = parentInfo,
                            version = extractVersion(parentTitle, leafTarget.url),
                            sizeText = extractSize(parentInfo),
                            iconUrl = normalizeIcon(parentIcon),
                            type = leafTarget.type,
                            pkgUrl = if (leafTarget.type == CatalogNodeType.PACKAGE) leafTarget.url else null,
                            linkUrl = if (leafTarget.type == CatalogNodeType.LINK) leafTarget.url else null,
                            isWebmanCore = isWebmanItem(
                                attrKey.ifBlank { targetSegId },
                                parentTitle,
                                parentInfo,
                                leafTarget.url,
                            ),
                        )
                    }
                    continue
                }

                // Se childView tinha apenas um Item/module-action arbitrário proibido, ignorar sem criar pasta vazia
                if (hasOnlyDisallowedLeafAction(childView)) {
                    continue
                }

                val children = parseView(childView, viewsById, visited)
                val title = SetupFormParser.sanitizeServerText(
                    tablePair(t, "title", itemsByKey).ifBlank { targetSegId },
                )
                val info = SetupFormParser.sanitizeServerText(tablePair(t, "info", itemsByKey))
                val icon = tablePair(t, "icon", itemsByKey)
                val isCore = isWebmanItem(attrKey, title, info, src)
                nodes += CatalogNode(
                    id = "${viewId}_${attrKey.ifBlank { targetSegId }}",
                    title = title,
                    info = info,
                    version = extractVersion(title, info),
                    sizeText = extractSize(info),
                    iconUrl = normalizeIcon(icon),
                    type = CatalogNodeType.FOLDER,
                    children = children,
                    isWebmanCore = isCore,
                )
            } else if (t != null) {
                buildLeafNode(viewId, t, itemsByKey)?.let { nodes += it }
            }
        }

        // Fallbacks diretos se houver <Item>/<I class=xmlnpsignup|module-action> na própria view
        val inlineItems = view.select("> I > Item, > I > I")
        for (itemEl in inlineItems) {
            val attrKey = itemEl.attr("attr").ifBlank { itemEl.attr("key") }.trim()
            if (attrKey.isEmpty() || attrKey in consumedKeys) continue
            val t = itemsByKey[attrKey] ?: continue
            consumedKeys += attrKey
            buildLeafNode(viewId, t, itemsByKey)?.let { nodes += it }
        }

        if (viewId.isNotEmpty()) visited.remove(viewId)
        return nodes
    }

    private data class LeafViewTarget(
        val type: CatalogNodeType,
        val url: String,
        val titleFallback: String,
        val infoFallback: String,
        val iconFallback: String,
    )

    private fun extractLeafPackageOrLinkFromView(childView: Element): LeafViewTarget? {
        if (childView.select("> I > Q, > Q").isNotEmpty()) return null
        val tMap = LinkedHashMap<String, Element>()
        for (t in childView.select("> A > T[key], > T[key]")) {
            val k = t.attr("key").trim()
            if (k.isNotEmpty()) tMap[k] = t
        }
        val leafItems = childView.select("> I > Item, > I > I")
        for (itemEl in leafItems) {
            val cls = itemEl.attr("class").lowercase()
            val attrKey = itemEl.attr("attr").ifBlank { itemEl.attr("key") }.trim()
            val t = tMap[attrKey] ?: tMap.values.firstOrNull() ?: continue
            val pkgSrc = tablePair(t, "pkg_src", tMap)
            val info = tablePair(t, "info", tMap)
            val modName = tablePair(t, "module_name", tMap)
            val modAction = tablePair(t, "module_action", tMap)
            val title = tablePair(t, "title", tMap)
            val icon = tablePair(t, "prod_pict_path", tMap).ifBlank { tablePair(t, "icon", tMap) }

            if ((cls.contains("xmlnpsignup") || info.equals("net_package_install", true) ||
                    modName.equals("net_package_install", true)) && isHttpUrl(pkgSrc)
            ) {
                return LeafViewTarget(CatalogNodeType.PACKAGE, pkgSrc, title, "", icon)
            }
            if (modName.equals("net_package_install", true) && isHttpUrl(modAction)) {
                return LeafViewTarget(CatalogNodeType.PACKAGE, modAction, title, "", icon)
            }
            if (modName.equals("webrender_plugin", true) && isHttpUrl(modAction)) {
                return LeafViewTarget(CatalogNodeType.LINK, modAction, title, info, icon)
            }
        }
        // Também checa <T key="pkg_link"> direto sem Item explícito
        tMap.values.firstOrNull { isHttpUrl(tablePair(it, "pkg_src", tMap)) }?.let { t ->
            return LeafViewTarget(
                type = CatalogNodeType.PACKAGE,
                url = tablePair(t, "pkg_src", tMap),
                titleFallback = tablePair(t, "title", tMap),
                infoFallback = "",
                iconFallback = tablePair(t, "prod_pict_path", tMap).ifBlank { tablePair(t, "icon", tMap) },
            )
        }
        return null
    }

    private fun hasOnlyDisallowedLeafAction(childView: Element): Boolean {
        if (childView.select("> I > Q, > Q").isNotEmpty()) return false
        return childView.select("> I > Item, > I > I").isNotEmpty()
    }

    private fun buildLeafNode(
        viewId: String,
        t: Element,
        itemsByKey: Map<String, Element>,
    ): CatalogNode? {
        val key = t.attr("key").trim()
        val title = SetupFormParser.sanitizeServerText(tablePair(t, "title", itemsByKey))
        if (title.isBlank()) return null

        val info = SetupFormParser.sanitizeServerText(tablePair(t, "info", itemsByKey))
        val icon = tablePair(t, "prod_pict_path", itemsByKey).ifBlank { tablePair(t, "icon", itemsByKey) }
        val moduleName = tablePair(t, "module_name", itemsByKey)
        val pkgSrc = tablePair(t, "pkg_src", itemsByKey)
        val moduleAction = tablePair(t, "module_action", itemsByKey)

        val resolvedType: CatalogNodeType
        val pkgUrl: String?
        val linkUrl: String?

        when {
            isHttpUrl(pkgSrc) -> {
                resolvedType = CatalogNodeType.PACKAGE
                pkgUrl = pkgSrc
                linkUrl = null
            }
            moduleName.equals("net_package_install", ignoreCase = true) && isHttpUrl(moduleAction) -> {
                resolvedType = CatalogNodeType.PACKAGE
                pkgUrl = moduleAction
                linkUrl = null
            }
            moduleName.equals("webrender_plugin", ignoreCase = true) && isHttpUrl(moduleAction) -> {
                resolvedType = CatalogNodeType.LINK
                pkgUrl = null
                linkUrl = moduleAction
            }
            isHttpUrl(moduleAction) && !moduleAction.endsWith(".pkg", ignoreCase = true) -> {
                resolvedType = CatalogNodeType.LINK
                pkgUrl = null
                linkUrl = moduleAction
            }
            else -> return null
        }

        return CatalogNode(
            id = "${viewId}_$key",
            title = title,
            info = info,
            version = extractVersion(title, info.ifBlank { pkgUrl ?: linkUrl.orEmpty() }),
            sizeText = extractSize(info),
            iconUrl = normalizeIcon(icon),
            type = resolvedType,
            pkgUrl = pkgUrl,
            linkUrl = linkUrl,
            isWebmanCore = isWebmanItem(key, title, info, pkgUrl ?: linkUrl.orEmpty()),
        )
    }

    private fun tablePair(t: Element?, key: String, itemsByKey: Map<String, Element>): String {
        if (t == null) return ""
        t.selectFirst("> P[key=$key]")?.let {
            return Parser.unescapeEntities(it.text(), false).trim()
        }
        val includeKey = t.attr("include").trim()
        if (includeKey.isNotEmpty()) {
            val baseT = itemsByKey[includeKey]
            baseT?.selectFirst("> P[key=$key]")?.let {
                return Parser.unescapeEntities(it.text(), false).trim()
            }
        }
        return ""
    }

    private fun normalizeIcon(raw: String): String =
        if (raw.startsWith("/")) raw.replace("//", "/") else ""

    private fun isHttpUrl(url: String): Boolean =
        url.startsWith("http://", ignoreCase = true) || url.startsWith("https://", ignoreCase = true)

    private fun isWebmanItem(key: String, title: String, info: String, ref: String): Boolean {
        val hay = "$key $title $info $ref".lowercase()
        return hay.contains("webman") || hay.contains("wm_updater") || key == "app101" || key == "app102"
    }

    private fun extractVersion(title: String, extra: String): String? =
        VERSION_EXTRACT.find(title)?.groupValues?.get(1)
            ?: VERSION_EXTRACT.find(extra)?.groupValues?.get(1)

    private fun extractSize(info: String): String? =
        SIZE_EXTRACT.find(info)?.groupValues?.get(1)
}
