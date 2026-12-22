package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

public class ArchiveExpenseDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        execution.setVariable("archived", true);
        execution.setVariable("reimbursementStatus", "ARCHIVED");
        System.out.printf("[系统] 归档报销单: businessKey=%s, paymentNo=%s%n",
                execution.getProcessInstanceBusinessKey(),
                execution.getVariable("paymentNo"));
    }
}
