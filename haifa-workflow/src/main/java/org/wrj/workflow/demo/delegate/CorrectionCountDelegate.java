package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

public class CorrectionCountDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        Object current = execution.getVariable("correctionCount");
        int count = current instanceof Number number ? number.intValue() : 0;
        count++;
        execution.setVariable("correctionCount", count);
        execution.setVariable("reimbursementStatus", "CORRECTION_REQUIRED");
        System.out.printf("[系统] 记录补正次数: correctionCount=%d%n", count);
    }
}
