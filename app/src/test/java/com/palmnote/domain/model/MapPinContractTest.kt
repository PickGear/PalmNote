package com.palmnote.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * MAP 载荷契约（底图钉点 P6 增量）：pins/underlay 的**纯新增**序列化——
 * 旧载荷（route/track/connect/underlay）roundtrip 逐字段不变，读旧不丢、写新兼容。
 */
class MapPinContractTest {

    @Test
    fun `pins 与 underlay 往返一致`() {
        val model = MapModel(
            route = listOf(MapPoint("入口", 35.0, 135.0)),
            underlay = "content://media/park-map",
            pins = listOf(
                MapPin(0.32f, 0.47f, "正门"),
                MapPin(0.71f, 0.22f, "")
            )
        )
        val parsed = parseMap(encodeMapModel(model))
        assertEquals(model.underlay, parsed.underlay)
        assertEquals(2, parsed.pins.size)
        assertEquals(0.32f, parsed.pins[0].x, 1e-6f)
        assertEquals(0.47f, parsed.pins[0].y, 1e-6f)
        assertEquals("正门", parsed.pins[0].label)
        assertEquals("", parsed.pins[1].label) // 空标注落库省略，读回为空串
    }

    @Test
    fun `旧载荷不含 pins 读回为空，route track 不受影响`() {
        val model = parseMap("""{"v":1,"route":[{"name":"A","lat":1.0,"lng":2.0}],"connect":false,""" +
            """"track":{"pts":[[3.0,4.0,10.0,5]],"stat":{"dist":100.0,"ascent":5.0,"descent":5.0,"dur":60,"n":1}},""" +
            """"underlay":"content://x"}""")
        assertTrue(model.pins.isEmpty())
        assertEquals(1, model.route.size)
        assertEquals(false, model.connect)
        assertEquals(1, model.track?.pts?.size)
        assertEquals("content://x", model.underlay)
    }

    @Test
    fun `坐标钳制外的脏数据按原值读回（解析层不擅自改数据）`() {
        val model = parseMap("""{"pins":[{"x":1.4,"y":-0.2,"label":"边缘"}]}""")
        assertEquals(1.4f, model.pins[0].x, 1e-6f)
        assertEquals(-0.2f, model.pins[0].y, 1e-6f)
        // 钳制是 UI 交互层的职责（编辑器写入前 coerce），契约层只忠实存取
    }
}
