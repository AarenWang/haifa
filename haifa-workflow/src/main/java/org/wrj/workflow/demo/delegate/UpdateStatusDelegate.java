package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

public class UpdateStatusDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        execution.setVariable("reimbursementStatus", "APPROVED");
        System.out.printf("[系统] 更新报销状态: businessKey=%s, amount=%s, status=APPROVED%n",
                execution.getProcessInstanceBusinessKey(),
                execution.getVariable("amount"));
    }
}
