package com.qavelyth.app

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ExamRulesTest {
    private fun all(v: Int) = Skill.entries.associateWith { v }

    @Test fun passesAtThreshold() = assertTrue(ExamRules.evaluate(all(75)).passed)

    @Test fun failsBelowOverall() = assertFalse(ExamRules.evaluate(all(74)).passed)

    @Test fun oneWeakSkillFailsDespiteHighTotal() {
        val result = ExamRules.evaluate(all(100) + (Skill.LISTENING to 59))
        assertFalse(result.passed)
        assertEquals(listOf(Skill.LISTENING), result.weakSkills)
    }
}
