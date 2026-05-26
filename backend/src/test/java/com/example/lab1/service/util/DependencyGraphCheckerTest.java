package com.example.lab1.service.util;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

import java.util.Map;

class DependencyGraphCheckerTest {

    @Test
    void wouldCreateCycle_selfDependency_returnsTrue() {
        assertTrue(DependencyGraphChecker.wouldCreateCycle(10L, 10L, DependencyGraphChecker.newAdjacency()));
    }

    @Test
    void wouldCreateCycle_emptyGraph_newEdge_noCycle() {
        Map<Long, java.util.List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
        assertFalse(DependencyGraphChecker.wouldCreateCycle(1L, 2L, adjacency));
    }

    @Test
    void wouldCreateCycle_directReverseEdge_createsCycle() {
        Map<Long, java.util.List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
        DependencyGraphChecker.addEdge(adjacency, 2L, 1L);
        assertTrue(DependencyGraphChecker.wouldCreateCycle(1L, 2L, adjacency));
    }

    @Test
    void wouldCreateCycle_indirectPath_createsCycle() {
        Map<Long, java.util.List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
        DependencyGraphChecker.addEdge(adjacency, 1L, 2L);
        DependencyGraphChecker.addEdge(adjacency, 2L, 3L);
        assertTrue(DependencyGraphChecker.wouldCreateCycle(3L, 1L, adjacency));
    }

    @Test
    void wouldCreateCycle_disjointNodes_noCycle() {
        Map<Long, java.util.List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
        DependencyGraphChecker.addEdge(adjacency, 1L, 2L);
        assertFalse(DependencyGraphChecker.wouldCreateCycle(3L, 1L, adjacency));
    }

    @Test
    void wouldCreateCycle_parallelBranches_noCycle() {
        Map<Long, java.util.List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
        DependencyGraphChecker.addEdge(adjacency, 1L, 2L);
        DependencyGraphChecker.addEdge(adjacency, 1L, 3L);
        assertFalse(DependencyGraphChecker.wouldCreateCycle(4L, 2L, adjacency));
    }

    @Test
    void wouldCreateCycle_longChain_closingEnd_createsCycle() {
        Map<Long, java.util.List<Long>> adjacency = DependencyGraphChecker.newAdjacency();
        DependencyGraphChecker.addEdge(adjacency, 1L, 2L);
        DependencyGraphChecker.addEdge(adjacency, 2L, 3L);
        DependencyGraphChecker.addEdge(adjacency, 3L, 4L);
        assertTrue(DependencyGraphChecker.wouldCreateCycle(4L, 1L, adjacency));
    }
}
