package com.webman.android.parser

import com.webman.android.data.parser.WmAppsXmlParser
import com.webman.android.model.CatalogNodeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WmAppsXmlParserTest {

    @Test
    fun parsesRealXmbmlStructureGroupsThirdPartyIntoHomebrewsAndFiltersArbitraryCommands() {
        val xml = """
            <X version="1.0">
                <V id="seg_apps_items">
                    <A>
                        <T key="inc">
                            <P key="icon"><>/dev_hdd0//game/XMBMANPLS/USRDIR/IMAGES/package.png</></P>
                        </T>
                        <T key="menu03">
                            <P key="title"><>★ Tools & Utilities</></P>
                        </T>
                        <T key="app001" include="inc">
                            <P key="title"><>prepISO 1.33</></P>
                            <P key="info"><>0.9 MB</></P>
                        </T>
                        <T key="app102" include="inc">
                            <P key="title"><>webMAN MOD Installer</></P>
                            <P key="info"><>13.6 MB</></P>
                        </T>
                        <T key="evil_cmd">
                            <P key="title"><>Comando Perigoso</></P>
                            <P key="module_name"><>idle_plugin</></P>
                            <P key="module_action"><>/delete.ps3/dev_hdd0/test</></P>
                        </T>
                    </A>
                    <I>
                        <Q class="type:x-xmb/folder-pixmap" key="menu03" attr="menu03" src="#seg_tools"/>
                        <Q class="type:x-xmb/folder-pixmap" key="app001" attr="app001" src="#app001_link"/>
                        <Q class="type:x-xmb/folder-pixmap" key="app102" attr="app102" src="#app102_link"/>
                        <I class="type:x-xmb/module-action" key="evil_cmd" attr="evil_cmd"/>
                    </I>
                </V>
                <!-- Comentário XMBML -->
                `<!-- Comentário com crase -->
                <V id="seg_tools">
                    <I><Q class="type:x-xmb/folder-pixmap" key="items" src="#seg_tools_items"/></I>
                </V>
                <V id="seg_tools_items">
                    <A>
                        <T key="tool01"><P key="title"><>HDD Atlas</></P><P key="info"><>400 KB</></P></T>
                    </A>
                    <I>
                        <Q class="type:x-xmb/folder-pixmap" key="tool01" attr="tool01" src="#tool01_link"/>
                    </I>
                </V>
                <V id="tool01_link">
                    <A>
                        <T key="pkg_link">
                            <P key="info"><>net_package_install</></P>
                            <P key="pkg_src"><>https://example.com/hdd_atlas.pkg</></P>
                        </T>
                    </A>
                    <I><Item class="type:x-xmb/xmlnpsignup" key="pkg_link" attr="pkg_link"/></I>
                </V>
                <V id="app001_link">
                    <A>
                        <T key="pkg_link">
                            <P key="info"><>net_package_install</></P>
                            <P key="pkg_src"><>https://example.com/prepISO_1.33.pkg</></P>
                        </T>
                    </A>
                    <I><Item class="type:x-xmb/xmlnpsignup" key="pkg_link" attr="pkg_link"/></I>
                </V>
                <V id="app102_link">
                    <A>
                        <T key="pkg_link">
                            <P key="info"><>net_package_install</></P>
                            <P key="pkg_src"><>https://example.com/webMAN_MOD_1.47.50_Installer.pkg</></P>
                        </T>
                    </A>
                    <I><Item class="type:x-xmb/xmlnpsignup" key="pkg_link" attr="pkg_link"/></I>
                </V>
            </X>
        """.trimIndent()

        val roots = WmAppsXmlParser.parse(xml)
        // webMAN MOD Installer fica na raiz; terceiros agrupados dentro de "Homebrews"
        assertEquals(2, roots.size)
        val wmNode = roots[0]
        assertEquals("webMAN MOD Installer", wmNode.title)
        assertEquals(CatalogNodeType.PACKAGE, wmNode.type)
        assertEquals("https://example.com/webMAN_MOD_1.47.50_Installer.pkg", wmNode.pkgUrl)
        assertEquals("/dev_hdd0/game/XMBMANPLS/USRDIR/IMAGES/package.png", wmNode.iconUrl)

        val homebrews = roots[1]
        assertEquals("Homebrews", homebrews.title)
        assertEquals(CatalogNodeType.FOLDER, homebrews.type)
        assertEquals(2, homebrews.children.size)

        val toolsFolder = homebrews.children[0]
        assertEquals("★ Tools & Utilities", toolsFolder.title)
        assertEquals(1, toolsFolder.children.size)
        assertEquals("HDD Atlas", toolsFolder.children[0].title)
        assertEquals(CatalogNodeType.PACKAGE, toolsFolder.children[0].type)

        assertEquals("prepISO 1.33", homebrews.children[1].title)
        assertFalse(roots.toString().contains("Comando Perigoso"))
    }

    @Test
    fun extractsWebmanMenuUpdateRefs() {
        val menuXml = """
            <X version="1.0">
                <V id="seg_webman_update">
                    <A>
                        <T key="wm_update_link">
                            <P key="title"><>Atualizar o webMAN MOD</></P>
                            <P key="info"><>Baixe a versão mais recente.</></P>
                        </T>
                    </A>
                </V>
                <V id="seg_webman_update_sublink">
                    <I>
                        <Q class="type:x-xmb/folder-pixmap" key="wm_apps_link" src="xmb://localhost/dev_hdd0/game/XMBMANPLS/USRDIR/FEATURES/wm_apps.xml#seg_apps_items"/>
                    </I>
                </V>
                <V id="seg_webman_update_link">
                    <A>
                        <T key="webman_update">
                            <P key="pkg_src"><>http://ps3.aldostools.org/webMAN_MOD_latest.pkg</></P>
                        </T>
                    </A>
                </V>
            </X>
        """.trimIndent()

        val refs = WmAppsXmlParser.parseWebmanMenuUpdateRefs(menuXml)
        assertEquals("/dev_hdd0/game/XMBMANPLS/USRDIR/FEATURES/wm_apps.xml", refs.wmAppsXmlPath)
        assertEquals("seg_apps_items", refs.rootSegmentId)
        assertNotNull(refs.updatePkgNode)
        assertTrue(refs.updatePkgNode!!.isWebmanCore)
        assertEquals("http://ps3.aldostools.org/webMAN_MOD_latest.pkg", refs.updatePkgNode!!.pkgUrl)
    }
}
