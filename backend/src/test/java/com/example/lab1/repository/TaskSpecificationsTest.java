package com.example.lab1.repository;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Optional;

/** {@link TaskSpecifications} 标题关键字 LIKE 模式（顺序子序列）单元测试。 */
class TaskSpecificationsTest {

    @Test
    void titleSubsequenceLikePattern_subsequence_forMathAnalysisKeyword() {
        assertEquals(Optional.of("%数%分%"), TaskSpecifications.titleSubsequenceLikePattern("数分"));
    }

    @Test
    void titleSubsequenceLikePattern_blank_returnsEmpty() {
        assertEquals(Optional.empty(), TaskSpecifications.titleSubsequenceLikePattern(null));
        assertEquals(Optional.empty(), TaskSpecifications.titleSubsequenceLikePattern(""));
        assertEquals(Optional.empty(), TaskSpecifications.titleSubsequenceLikePattern("   "));
    }

    @Test
    void titleSubsequenceLikePattern_escapesLikeMetacharacters() {
        Optional<String> p = TaskSpecifications.titleSubsequenceLikePattern("a%b_c");
        assertTrue(p.isPresent());
        String s = p.get();
        assertTrue(s.contains("\\%"), "应转义 %");
        assertTrue(s.contains("\\_"), "应转义 _");
    }
}
