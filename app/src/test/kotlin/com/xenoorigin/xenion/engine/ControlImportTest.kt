package com.xenoorigin.xenion.engine

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class ControlImportTest {
    private val screen = ControlImport.Screen(800f, 360f)

    @Test fun pojavLayoutsAreKept() {
        val json = """{"version":6,"scaledAt":100,"mControlDataList":[{"name":"Jump","keycodes":[32]}],"mDrawerDataList":[],"mJoystickDataList":[]}"""
        val r = ControlImport.convert(json, "mine.json", screen)
        assertEquals(ControlImport.Format.POJAV, r.format)
        assertEquals(1, r.buttons)
        assertEquals(6, JSONObject(r.json).getInt("version"))
    }

    @Test fun fclControllerBecomesEngineLayout() {
        val json = """
        {"id":"00000000","name":"Default","controllerVersion":21,
         "buttonStyles":[{"name":"Default","fillColor":1291845632,"strokeColor":-1,"strokeWidth":10,"cornerRadius":100}],
         "viewGroups":[
          {"id":"a","name":"Main","visibility":"VISIBLE","viewData":{
            "buttonList":[
              {"id":"1","text":"E","style":"Default","baseInfo":{"visibilityType":"IN_GAME","xPosition":800,"yPosition":750,"sizeType":"PERCENTAGE",
                "percentageWidth":{"reference":"SCREEN_HEIGHT","size":140},"percentageHeight":{"reference":"SCREEN_HEIGHT","size":140}},
               "event":{"pressEvent":{"outputKeycodes":[18]}}},
              {"id":"2","text":"×","style":"Default","baseInfo":{"xPosition":0,"yPosition":0,"sizeType":"ABSOLUTE","absoluteWidth":60,"absoluteHeight":40},
               "event":{"pressEvent":{"outputKeycodes":[1000]}}},
              {"id":"3","text":"▼","style":"Default","baseInfo":{"xPosition":10,"yPosition":10},
               "event":{"clickEvent":{"autoKeep":true,"outputKeycodes":[42]}}},
              {"id":"4","text":"?","baseInfo":{},"event":{"pressEvent":{"outputKeycodes":[]}}}
            ],
            "directionList":[{"id":"d","style":"Default","baseInfo":{"xPosition":50,"yPosition":900,"percentageWidth":{"reference":"SCREEN_HEIGHT","size":400}},"event":{}}]}},
          {"id":"b","name":"Hidden","visibility":"INVISIBLE","viewData":{"buttonList":[{"id":"5","text":"X","baseInfo":{},"event":{"pressEvent":{"outputKeycodes":[45]}}}]}}
         ]}""".trimIndent()
        val r = ControlImport.convert(json, "fcl.json", screen)
        assertEquals(ControlImport.Format.FCL, r.format)
        assertEquals(3, r.buttons)
        assertEquals(1, r.joysticks)
        assertEquals(2, r.skipped) // one with no keys, one in a hidden group
        val o = JSONObject(r.json)
        assertEquals(8, o.getInt("version"))
        val e = o.getJSONArray("mControlDataList").getJSONObject(0)
        assertEquals(69, e.getJSONArray("keycodes").getInt(0)) // FCL 18 (E) -> GLFW 69
        assertEquals(360 * 0.14, e.getDouble("width"), 0.01)
        assertTrue(e.getString("dynamicX").contains("0.8000"))
        assertEquals(false, e.getBoolean("displayInMenu"))
        val mouse = o.getJSONArray("mControlDataList").getJSONObject(1)
        assertEquals(-3, mouse.getJSONArray("keycodes").getInt(0)) // left click
        assertEquals(60.0, mouse.getDouble("width"), 0.01)
        val shift = o.getJSONArray("mControlDataList").getJSONObject(2)
        assertEquals(340, shift.getJSONArray("keycodes").getInt(0))
        assertTrue(shift.getBoolean("isToggle"))
        assertEquals(144.0, o.getJSONArray("mJoystickDataList").getJSONObject(0).getDouble("width"), 0.01)
    }

    @Test fun zalithLayoutBecomesEngineLayout() {
        val json = """
        {"info":{"name":"My Zalith","author":"me"},"editorVersion":12,
         "styles":[{"name":"Blue","uuid":"s1","lightStyle":{"alpha":0.5,"backgroundColor":4278190335,"borderColor":4294967295,"borderWidth":2,"borderRadius":{"topStart":10,"topEnd":10,"bottomEnd":10,"bottomStart":10}}}],
         "layers":[
          {"name":"Main","uuid":"l1","hide":false,"visibilityType":"in_game",
           "normalButtons":[
             {"text":{"default":"Jump"},"uuid":"b1","position":{"x":10000,"y":10000},
              "buttonSize":{"type":"dp","widthDp":70,"heightDp":70},"buttonStyle":"s1",
              "clickEvents":[{"type":"key","key":"GLFW_KEY_SPACE"}],"isSwipple":true},
             {"text":{"default":"Hit"},"uuid":"b2","position":{"x":5000,"y":0},
              "buttonSize":{"type":"percentage","widthPercentage":1400,"heightPercentage":1400,"widthReference":"screen_height","heightReference":"screen_height"},
              "clickEvents":[{"type":"key","key":"GLFW_MOUSE_BUTTON_LEFT"}],"isToggleable":true},
             {"text":{"default":"Layer"},"uuid":"b3","position":{"x":0,"y":0},"clickEvents":[{"type":"switch_layer","key":"l2"}]}
           ],
           "joystickButtons":[{"uuid":"j","position":{"x":0,"y":10000},"sizeType":"percentage","sizePercentage":2500}]},
          {"name":"Extra","uuid":"l2","hide":true,"normalButtons":[{"text":{"default":"F5"},"clickEvents":[{"type":"key","key":"GLFW_KEY_F5"}]}]}
         ]}""".trimIndent()
        val r = ControlImport.convert(json, "z.json", screen)
        assertEquals(ControlImport.Format.ZALITH, r.format)
        assertEquals("My Zalith", r.name)
        assertEquals(2, r.buttons)
        assertEquals(1, r.joysticks)
        assertEquals(2, r.skipped)
        val list = JSONObject(r.json).getJSONArray("mControlDataList")
        val jump = list.getJSONObject(0)
        assertEquals(32, jump.getJSONArray("keycodes").getInt(0))
        assertEquals(70.0, jump.getDouble("width"), 0.01)
        assertTrue(jump.getBoolean("isSwipeable"))
        assertEquals(false, jump.getBoolean("displayInMenu"))
        // blue at alpha 0.5
        assertEquals(0x7F0000FF, jump.getInt("bgColor"))
        val hit = list.getJSONObject(1)
        assertEquals(-3, hit.getJSONArray("keycodes").getInt(0))
        assertEquals(360 * 0.14, hit.getDouble("width"), 0.01)
        assertTrue(hit.getBoolean("isToggle"))
        assertEquals(90.0, JSONObject(r.json).getJSONArray("mJoystickDataList").getJSONObject(0).getDouble("width"), 0.01)
    }

    @Test fun unknownFilesAreRefused() {
        for (bad in listOf("not json", """{"hello":1}""", """{"mControlDataList":[]}""")) {
            try { ControlImport.convert(bad, "x.json", screen); fail(bad) } catch (e: ControlImport.ImportException) { }
        }
    }

    @Test fun fileNamesAreSafe() {
        assertEquals("My_Layout.json", ControlImport.fileName("My Layout"))
        assertEquals("etcpasswd.json", ControlImport.fileName("../../etc/passwd"))
        assertEquals("imported.json", ControlImport.fileName("ป่าไม้"))
    }
}
