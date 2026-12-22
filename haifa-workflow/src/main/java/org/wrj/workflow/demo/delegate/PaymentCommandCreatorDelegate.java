package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

public class PaymentCommandCreatorDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        String businessKey = execution.getProcessInstanceBusinessKey();
        String paymentNo = "PAY-" + businessKey;
        execution.setVariable("paymentNo", paymentNo);
        execution.setVariable("reimbursementStatus", "PAYMENT_PENDING");
        System.out.printf("[系统] 生成付款指令: businessKey=%s, paymentNo=%s, amount=%s%n",
                businessKey, paymentNo, execution.getVariable("amount"));
    }
}
