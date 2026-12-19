package com.palmnote.ui.life

import com.palmnote.data.db.entity.LifeItem
import com.palmnote.data.db.entity.LifeTemplate
import com.palmnote.domain.util.LifeTemplateKind
import com.palmnote.domain.util.getKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * 详情页结构区的 **showInDetail 过滤**（生日 v2 配置型字段收口）：
 * reminder / lunar / advanceDays 这类「配置」字段置 showInDetail=false 后，
 * 结构区不再渲染（主视野让给内容）；字段仍可被 hero / 提醒行专属渲染读取。
 *
 * 断言口径：按「手」分组的组 fieldKey=null，**不能**按 fieldKey 断言——
 * 抽平所有行的 label（= 字段 label，用户语言）做成员判断。
 */
class DetailShowInDetailTest {

    private fun template(fieldsConfig: String) = LifeTemplate(
        id = 1,
        name = "生日",
        category = "时间",
        icon = "cake",
        color = "#0891B2",
        fieldsConfig = fieldsConfig,
        layoutType = "card",
        availableLayouts = """["card","list"]""",
        statusFlowConfig = "{}",
        linkConfig = "{}"
    )

    /** 组内所有行的 label 集合（DetailRowModel 是 sealed interface，按子类抽 label）。 */
    private fun rowLabels(ui: com.palmnote.ui.life.DetailUi): Set<String> =
        ui.groups
            .flatMap { group -> group.rows }
            .mapNotNull { row ->
                when (row) {
                    is com.palmnote.ui.life.DetailRowModel.Kv -> row.label
                    is com.palmnote.ui.life.DetailRowModel.Toggle -> row.label
                    is com.palmnote.ui.life.DetailRowModel.Swatch -> row.label
                    is com.palmnote.ui.life.DetailRowModel.Link -> row.label
                    else -> null
                }
            }.toSet()

    @Test
    fun `showInDetail_false 的字段退出结构区`() {
        val ui = DetailAssembler.assemble(
            item = LifeItem(
                id = 1, templateId = 1, title = "妈妈生日",
                fieldsData = """{"date":631180800000,"reminder":"true","advanceDays":"3","lunar":"false","note":"记得订蛋糕"}"""
            ),
            template = template(
                """[{"key":"date","label":"日期","type":"DATE","showInDetail":false},""" +
                    """{"key":"reminder","label":"提醒","type":"BOOLEAN","showInDetail":false},""" +
                    """{"key":"advanceDays","label":"提前提醒","type":"NUMBER","showInDetail":false},""" +
                    """{"key":"lunar","label":"按农历重复","type":"BOOLEAN","showInDetail":false},""" +
                    """{"key":"note","label":"备注","type":"TEXT","showInDetail":true}]"""
            )
        )
        val labels = rowLabels(ui)
        // 配置型字段退出（label 不在结构区）
        assertFalse("提醒不应渲染", labels.contains("提醒"))
        assertFalse("提前提醒不应渲染", labels.contains("提前提醒"))
        assertFalse("按农历重复不应渲染", labels.contains("按农历重复"))
        // 内容字段照常渲染；date 被英雄区消费（consumed）也不出现
        assertTrue("备注应渲染", labels.contains("备注"))
        assertFalse("日期已被英雄区消费", labels.contains("日期"))
    }

    @Test
    fun `缺省 showInDetail 的旧数据照常渲染`() {
        // 旧 fieldsConfig 无 showInDetail 键 → 默认 true → 照常进结构区（向后兼容零迁移）
        val ui = DetailAssembler.assemble(
            item = LifeItem(id = 1, templateId = 1, title = "记录", fieldsData = """{"note":"内容"}"""),
            template = template("""[{"key":"note","label":"备注","type":"TEXT"}]""")
        )
        assertTrue(rowLabels(ui).contains("备注"))
    }

    @Test
    fun `生日模板 kind 判据不变`() {
        val ui = DetailAssembler.assemble(
            item = LifeItem(id = 1, templateId = 1, title = "妈妈生日", fieldsData = "{}"),
            template = template("""[]""")
        )
        assertEquals(com.palmnote.domain.util.LifeTemplateKind.BIRTHDAY, ui.ctx.template.getKind())
    }
}
