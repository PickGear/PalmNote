package com.palmnote.ui.life

import com.palmnote.domain.model.FieldConfig
import com.palmnote.domain.model.FieldType
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * 字段编解码的**往返**钉子（编辑回显链）：decode → encode 走一圈，值不能变形。
 * 本文件钉住的是相册（IMAGE）对象数组的回显——曾经 joinToString 把多张并成一条，
 * 编辑保存即丢图（数据丢失级，2026-11-14 修）。
 */
class LifeFieldCodecRoundTripTest {

    private val imageField = FieldConfig("photos", "生日照片", FieldType.IMAGE)

    @Test
    fun `相册对象数组原样回表单`() {
        val payload = """[{"p":"content://a"},{"p":"/data/b.jpg","t":"标题"}]"""
        val el = Json.parseToJsonElement(payload)
        val decoded = decodeFieldValue(imageField, el)
        assertEquals(payload, decoded)
        // 回表单后 parsePhotos 能读出两张（渲染口径）
        assertEquals(2, com.palmnote.ui.life.parsePhotos(decoded).size)
    }

    @Test
    fun `多选数组维持逗号合并口径`() {
        val multi = FieldConfig("category", "分类", FieldType.MULTI_SELECT)
        val el = JsonArray(listOf(JsonPrimitive("日用"), JsonPrimitive("数码")))
        assertEquals("日用,数码", decodeFieldValue(multi, el))
    }

    @Test
    fun `相册往返 decode再encode 载荷不变形`() {
        val payload = """[{"p":"content://a"},{"p":"content://b"}]"""
        val el = Json.parseToJsonElement(payload)
        val decoded = decodeFieldValue(imageField, el) ?: return assertEquals("decode 应非空", "")
        // 落库形态：载荷原文作为字符串 primitive 存进 fieldsData（读端 parsePhotos 解析）
        val encoded = encodeFieldValue(imageField, decoded)
        val stored = (encoded as? JsonPrimitive)?.content
        assertEquals(Json.parseToJsonElement(payload), Json.parseToJsonElement(stored.orEmpty()))
    }

    @Test
    fun `单图裸路径与对象载荷都认`() {
        // 旧单图：裸路径字符串（primitive）
        assertEquals("/data/old.jpg", decodeFieldValue(imageField, JsonPrimitive("/data/old.jpg")))
        // 新单对象：{"p":...}
        assertEquals("""{"p":"content://x"}""", decodeFieldValue(imageField, Json.parseToJsonElement("""{"p":"content://x"}""")))
    }
}
