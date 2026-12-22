package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

public class EscalateToManualDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        execution.setVariable("reimbursementStatus", "MANUAL_REQUIRED");
        System.out.printf("[系统] 补正次数已达上限，终止流程并转人工处理: businessKey=%s, correctionCount=%s%n",
                execution.getProcessInstanceBusinessKey(),
                execution.getVariable("correctionCount"));
    }
}
