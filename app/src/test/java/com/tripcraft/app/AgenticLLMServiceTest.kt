package com.tripcraft.app

import com.tripcraft.app.features.agent.AgentAction
import com.tripcraft.app.features.agent.AgentResponse
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AgenticLLMServiceTest {

    @Test
    fun testAgentResponseStructure() {
        val actions = listOf(
            AgentAction("CreateTripTool", "Created new trip 'Trip to Paris'", true),
            AgentAction("SetBudgetTool", "Updated trip budget target to 2000.0", true)
        )

        val response = AgentResponse(
            replyText = "Agentic LLM Execution Complete!",
            executedActions = actions
        )

        assertNotNull(response)
        assertEquals(2, response.executedActions.size)
        assertEquals("CreateTripTool", response.executedActions[0].toolName)
        assertTrue(response.executedActions[0].success)
        assertEquals("SetBudgetTool", response.executedActions[1].toolName)
    }

    @Test
    fun testAgentActionDataClass() {
        val action = AgentAction("AddExpenseTool", "Added expense 50.0", true)
        assertEquals("AddExpenseTool", action.toolName)
        assertEquals("Added expense 50.0", action.description)
        assertTrue(action.success)
    }
}
