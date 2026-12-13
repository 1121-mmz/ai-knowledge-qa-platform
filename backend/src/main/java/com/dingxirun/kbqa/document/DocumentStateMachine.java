package com.dingxirun.kbqa.document;

import com.dingxirun.kbqa.common.BusinessException;
import com.dingxirun.kbqa.common.ErrorCode;
import org.springframework.stereotype.Component;

@Component
public class DocumentStateMachine {

    public void assertTransition(Integer fromCode, DocumentStatus target) {
        DocumentStatus from = DocumentStatus.fromCode(fromCode);
        if (!from.canTransitionTo(target)) {
            throw new BusinessException(
                    ErrorCode.ILLEGAL_STATE,
                    "不能从“" + from.label() + "”流转到“" + target.label() + "”"
            );
        }
    }
}
