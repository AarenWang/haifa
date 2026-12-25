package org.wrj.workflow.demo.delegate;

import org.flowable.engine.delegate.DelegateExecution;
import org.flowable.engine.delegate.JavaDelegate;

import java.math.BigDecimal;

public class InvoiceValidationDelegate implements JavaDelegate {
    @Override
    public void execute(DelegateExecution execution) {
        String invoiceNo = (String) execution.getVariable("invoiceNo");
        BigDecimal amount = toBigDecimal(execution.getVariable("amount"));

        boolean valid = invoiceNo != null
                && !invoiceNo.isBlank()
                && !invoiceNo.toUpperCase().startsWith("INVALID")
                && amount != null
                && amount.signum() > 0;

        execution.setVariable("invoiceValid", valid);
        System.out.printf("[系统] 自动校验发票: invoiceNo=%s, amount=%s, valid=%s%n",
                invoiceNo, amount, valid);
    }

    private BigDecimal toBigDecimal(Object value) {
        if (value == null) {
            return null;
        }
        if (value instanceof BigDecimal decimal) {
            return decimal;
        }
        return new BigDecimal(value.toString());
    }
}
