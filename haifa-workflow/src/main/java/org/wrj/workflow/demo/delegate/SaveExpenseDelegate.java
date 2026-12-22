package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

public class SaveExpenseDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        execution.setVariable("reimbursementStatus", "SUBMITTED");
        System.out.printf("[系统] 保存报销单: businessKey=%s, employee=%s, amount=%s%n",
                execution.getProcessInstanceBusinessKey(),
                execution.getVariable("employeeId"),
                execution.getVariable("amount"));
    }
}
