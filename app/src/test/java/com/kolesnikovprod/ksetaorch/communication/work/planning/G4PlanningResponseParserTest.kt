package com.kolesnikovprod.ksetaorch.communication.work.planning

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Проверяет строгую границу JSON-плана G4.
 *
 * @author Stephan Kolesnikov
 * @since 0.4
 */
class G4PlanningResponseParserTest {
    @Test fun `rejects duplicate escaped and nested planner keys`() {
        listOf(
            """{"type":"plan","type":"refusal","reason":"no"}""",
            """{"type":"plan","steps":[{"action":"torch_on","act\u0069on":"torch_off","input":{}}]}""",
            """{"type":"plan","steps":[{"action":"alarm_after_minutes","input":{"minutes":5,"minutes":10}}]}""",
        ).forEach { source ->
            assertTrue(source, G4PlanningResponseParser.parse(source, setOf("torch_on", "torch_off", "alarm_after_minutes")) is PlanningParseResult.Failure)
        }
    }

    @Test fun `rejects unknown and conflicting envelope and step fields`() {
        listOf(
            """{"type":"plan","risk_level":"low","steps":[{"action":"torch_on","input":{}}]}""",
            """{"type":"refusal","reason":"no","steps":[{"action":"torch_on"}]}""",
            """{"type":"clarification","question":"Что?","requiresConfirmation":false}""",
            """{"type":"plan","steps":[{"action":"torch_on","requires_confirmation":false,"input":{}}]}""",
            """{"type":"plan","steps":[{"action":"torch_on","action_name":"torch_off","input":{}}]}""",
            """{"type":"plan","steps":[{"action":"torch_on","instruction":"one","command":"two","input":{}}]}""",
            """{"type":"plan","comment":false,"steps":[{"action":"torch_on","input":{}}]}""",
        ).forEach { source ->
            assertTrue(source, G4PlanningResponseParser.parse(source, setOf("torch_on", "torch_off")) is PlanningParseResult.Failure)
        }
    }

    @Test fun `rejects oversized and deeply nested responses before materializing JSON`() {
        val oversized = """{"type":"refusal","reason":"${"x".repeat(65_536)}"}"""
        val deep = """{"type":"plan","steps":[{"action":"torch_on","input":{"x":${"[".repeat(33)}0${"]".repeat(33)}}}]}"""
        listOf(oversized, deep).forEach { source ->
            assertTrue(G4PlanningResponseParser.parse(source, setOf("torch_on")) is PlanningParseResult.Failure)
        }
    }

    @Test fun `accepts aliases separately and preserves nested content without treating text as keys`() {
        val source = """{"type":"plan","comment":"Короткий комментарий","steps":[{"action_name":"obsidian_note_write","command":"Запиши заметку","input":{"title":"Текст","markdown_body":"Текст \"action\": и {скобки} внутри строки","metadata":{"title":"Вложенное значение"}}}]}"""
        val result = G4PlanningResponseParser.parse(source, setOf("obsidian_note_write")) as PlanningParseResult.Success
        val plan = result.plan as KsenaxWorkPlan.ActionPlan
        assertEquals("obsidian_note_write", plan.steps.single().actionName)
        assertEquals("Запиши заметку", plan.steps.single().instruction)
        assertTrue(plan.steps.single().plannerInputJson!!.contains("Вложенное значение"))
    }

    @Test fun `accepts one exact JSON fence without repairing its body`() {
        val json = """{"type":"plan","steps":[{"action":"torch_on","input":{}}]}"""
        assertTrue(G4PlanningResponseParser.parse("```json\n$json\n```", setOf("torch_on")) is PlanningParseResult.Success)
        listOf("prefix\n```json\n$json\n```", "```json\n$json\n```\nexplanation", "```json",
            "```json\n$json$json\n```", "```json\n{\"type\":\"plan\"\n```").forEach { text ->
            assertTrue(text, G4PlanningResponseParser.parse(text, setOf("torch_on")) is PlanningParseResult.Failure)
        }
    }

    @Test
    fun `accepts an ordered plan with allowed actions`() {
        val result = G4PlanningResponseParser.parse(
            rawText = """
                {"type":"plan","steps":[
                  {"id":"step_1","action":"torch_on","instruction":"Включи фонарик","input":{}},
                  {"id":"step_2","action":"alarm_after_minutes","instruction":"Поставь будильник","input":{"minutes":5,"count":3}}
                ]}
            """.trimIndent(),
            allowedActionNames = setOf("torch_on", "alarm_after_minutes"),
        )

        assertTrue(result is PlanningParseResult.Success)
        val plan = (result as PlanningParseResult.Success).plan as KsenaxWorkPlan.ActionPlan
        assertEquals(listOf("torch_on", "alarm_after_minutes"), plan.steps.map { it.actionName })
        assertEquals("{\"minutes\":5,\"count\":3}", plan.steps[1].plannerInputJson)
    }

    @Test
    fun `rejects an action outside the runtime catalog`() {
        val result = G4PlanningResponseParser.parse(
            rawText = """{"type":"plan","steps":[{"action":"invented_tool","input":{}}]}""",
            allowedActionNames = setOf("torch_on"),
        )

        assertTrue(result is PlanningParseResult.Failure)
    }

    @Test fun `rejects surrounding prose multiple roots and wrong scalar types`() {
        listOf("prefix {\"type\":\"refusal\",\"reason\":\"no\"}",
            """{"type":"refusal","reason":"no"}{"type":"refusal","reason":"yes"}""",
            """{"type":"clarification","question":123}""",
            """{"type":"plan","steps":[{"action":"torch_on","instruction":true}]}""")
            .forEach { assertTrue(G4PlanningResponseParser.parse(it, setOf("torch_on")) is PlanningParseResult.Failure) }
    }
}
