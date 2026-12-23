package com.kovedash.app.ui

import org.junit.Assert.assertTrue
import org.junit.Test
import com.kovedash.app.ui.LaunchCheck.*

class DisplayVerdictTest {
    @Test fun compareFlags() {
        assertTrue(displayVerdict(YES,NO,YES,YES,null).contains("PUBLIC追加"))
        assertTrue(displayVerdict(YES,NO,NO,YES,null).contains("PRESENTATION"))
        assertTrue(displayVerdict(YES,YES,YES,YES,true).contains("従来方式"))
    }
    @Test fun avoidMisattribution() {
        assertTrue(displayVerdict(NO,NO,NO,NO,false).contains("通常画面"))
        assertTrue(displayVerdict(YES,NO,NO,NO,false).contains("埋め込み"))
        assertTrue(displayVerdict(YES,NO,NO,NO,null).contains("解決しません"))
        assertTrue(displayVerdict(YES,NO,ERROR,NO,false).contains("失敗"))
        assertTrue(displayVerdict(YES,ERROR,YES,YES,true).contains("比較できません"))
    }
}
