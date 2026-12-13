package com.dingxirun.kbqa.document;

import com.dingxirun.kbqa.common.BusinessException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DocumentStateMachineTest {

    private final DocumentStateMachine machine = new DocumentStateMachine();

    @Test
    void allowsMainWorkflowTransitions() {
        assertDoesNotThrow(() -> machine.assertTransition(
                DocumentStatus.DRAFT.code(), DocumentStatus.PROCESSING));
        assertDoesNotThrow(() -> machine.assertTransition(
                DocumentStatus.PROCESSING.code(), DocumentStatus.PENDING_REVIEW));
        assertDoesNotThrow(() -> machine.assertTransition(
                DocumentStatus.PENDING_REVIEW.code(), DocumentStatus.PUBLISHED));
        assertDoesNotThrow(() -> machine.assertTransition(
                DocumentStatus.PUBLISHED.code(), DocumentStatus.ARCHIVED));
    }

    @Test
    void rejectsIllegalTransitions() {
        assertThrows(BusinessException.class, () -> machine.assertTransition(
                DocumentStatus.PUBLISHED.code(), DocumentStatus.DRAFT));
        assertThrows(BusinessException.class, () -> machine.assertTransition(
                DocumentStatus.ARCHIVED.code(), DocumentStatus.PUBLISHED));
        assertThrows(BusinessException.class, () -> machine.assertTransition(
                DocumentStatus.DRAFT.code(), DocumentStatus.PUBLISHED));
    }

    @Test
    void supportsFailureAndRetryBranch() {
        assertDoesNotThrow(() -> machine.assertTransition(
                DocumentStatus.PROCESSING.code(), DocumentStatus.FAILED));
        assertDoesNotThrow(() -> machine.assertTransition(
                DocumentStatus.FAILED.code(), DocumentStatus.PENDING_REVIEW));
    }
}
