package org.wrj.workflow.demo;

import org.flowable.engine.ManagementService;
import org.flowable.engine.ProcessEngine;
import org.flowable.engine.RuntimeService;
import org.flowable.engine.TaskService;
import org.flowable.engine.runtime.ProcessInstance;
import org.flowable.job.api.Job;
import org.flowable.task.api.Task;

import java.io.IOException;
import java.io.InputStream;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class ExpenseReimbursementDemoApp {
    private static final String PROCESS_KEY = "expenseReimbursement";

    private ExpenseReimbursementDemoApp() {
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 2 || (args.length == 2
                && !args[1].equals("payment") && !args[1].equals("parallel-audit"))) {
            throw new IllegalArgumentException("Usage: [expense.bpmn20.xml [payment|parallel-audit]]");
        }
        ProcessEngine engine = WorkflowSupport.createInMemoryEngine();
        try {
            if (args.length == 0) {
                WorkflowSupport.deployProcesses(engine);
            } else {
                try (InputStream bpmn = Files.newInputStream(Path.of(args[0]))) {
                    engine.getRepositoryService().createDeployment()
                            .addInputStream("expense-reimbursement.bpmn20.xml", bpmn)
                            .deploy();
                }
            }
            if (args.length == 2) {
                runThresholdProbe(engine, args[1]);
                return;
            }
            runSmallExpenseScenario(engine);
            runMediumExpenseWithParallelAndTimeoutScenario(engine);
            runLargeExpenseWithCeoScenario(engine);
            runRejectionAndCorrectionScenario(engine);
            runMaxCorrectionEscalationScenario(engine);
        } finally {
            engine.close();
        }
    }

    private static void runThresholdProbe(ProcessEngine engine, String expectedRoute) {
        String processInstanceId = startExpense(engine, "EXP-THRESHOLD-001",
                "zhangsan", "lisi", "ceo", "5500", "INV-THRESHOLD-001");
        TaskService taskService = engine.getTaskService();
        completeTask(taskService, processInstanceId, "submitExpense", Map.of());
        completeTask(taskService, processInstanceId, "managerApproval", Map.of("approved", true));

        var activeTasks = taskService.createTaskQuery().processInstanceId(processInstanceId).list()
                .stream().map(Task::getTaskDefinitionKey).sorted().toList();
        var expectedTasks = expectedRoute.equals("payment")
                ? List.of("paymentTask")
                : List.of("complianceReview", "financeReview");
        if (!activeTasks.equals(expectedTasks)) {
            throw new IllegalStateException("Expected " + expectedTasks + " after manager approval, got " + activeTasks);
        }
        System.out.println("5500 routing verified: " + activeTasks);
        if (expectedRoute.equals("parallel-audit")) {
            completeTask(taskService, processInstanceId, "financeReview", Map.of("financeApproved", true));
            completeTask(taskService, processInstanceId, "complianceReview", Map.of("complianceApproved", true));
        }
        completeTask(taskService, processInstanceId, "paymentTask", Map.of());
        assertEnded(engine, processInstanceId);
    }

    private static void runSmallExpenseScenario(ProcessEngine engine) {
        System.out.println("\n=== 场景一：小额报销（<= 5000，仅部门经理审批） ===");
        String processInstanceId = startExpense(engine, "EXP-SMALL-001",
                "zhangsan", "lisi", "ceo", "1200", "INV-2026-0001");

        TaskService taskService = engine.getTaskService();
        completeTask(taskService, processInstanceId, "submitExpense", Map.of());
        completeTask(taskService, processInstanceId, "managerApproval", Map.of("approved", true));
        completeTask(taskService, processInstanceId, "paymentTask", Map.of());

        assertEnded(engine, processInstanceId);
    }

    private static void runMediumExpenseWithParallelAndTimeoutScenario(ProcessEngine engine) {
        System.out.println("\n=== 场景二：中额报销（5000 < 金额 <= 50000，并行审核 + 付款超时） ===");
        String processInstanceId = startExpense(engine, "EXP-MEDIUM-001",
                "zhangsan", "lisi", "ceo", "18000", "INV-2026-0002");

        TaskService taskService = engine.getTaskService();
        completeTask(taskService, processInstanceId, "submitExpense", Map.of());
        completeTask(taskService, processInstanceId, "managerApproval", Map.of("approved", true));

        // 财务审核与合规审核并行存在，二者都完成后才能汇合
        completeTask(taskService, processInstanceId, "financeReview", Map.of("financeApproved", true));
        completeTask(taskService, processInstanceId, "complianceReview", Map.of("complianceApproved", true));

        // 付款任务等待 48 小时内完成；这里手动触发定时器，模拟付款超时
        triggerPaymentTimeout(engine, processInstanceId);
        completeTask(taskService, processInstanceId, "financeSupervisorIntervene", Map.of());
        // 超时边界事件不打断原付款任务，付款任务仍然可以继续完成
        completeTask(taskService, processInstanceId, "paymentTask", Map.of());

        assertEnded(engine, processInstanceId);
    }

    private static void runLargeExpenseWithCeoScenario(ProcessEngine engine) {
        System.out.println("\n=== 场景三：大额报销（> 50000，增加总经理审批） ===");
        String processInstanceId = startExpense(engine, "EXP-LARGE-001",
                "zhangsan", "lisi", "ceo", "80000", "INV-2026-0003");

        TaskService taskService = engine.getTaskService();
        completeTask(taskService, processInstanceId, "submitExpense", Map.of());
        completeTask(taskService, processInstanceId, "managerApproval", Map.of("approved", true));
        completeTask(taskService, processInstanceId, "financeReview", Map.of("financeApproved", true));
        completeTask(taskService, processInstanceId, "complianceReview", Map.of("complianceApproved", true));
        completeTask(taskService, processInstanceId, "ceoApproval", Map.of("ceoApproved", true));
        completeTask(taskService, processInstanceId, "paymentTask", Map.of());

        assertEnded(engine, processInstanceId);
    }

    private static void runRejectionAndCorrectionScenario(ProcessEngine engine) {
        System.out.println("\n=== 场景四：发票校验失败 + 经理驳回，补正后重新提交 ===");
        String processInstanceId = startExpense(engine, "EXP-CORRECTION-001",
                "zhangsan", "lisi", "ceo", "3000", "INVALID-001");

        TaskService taskService = engine.getTaskService();
        completeTask(taskService, processInstanceId, "submitExpense", Map.of());

        // 第一次：发票无效，员工补正发票后重新提交
        completeTask(taskService, processInstanceId, "correctMaterial",
                Map.of("invoiceNo", "INV-FIXED-001"));

        // 第二次：部门经理拒绝，员工补正后重新提交
        completeTask(taskService, processInstanceId, "managerApproval", Map.of("approved", false));
        completeTask(taskService, processInstanceId, "correctMaterial", Map.of("note", "补充费用说明"));

        // 再次提交后审批通过并付款归档
        completeTask(taskService, processInstanceId, "managerApproval", Map.of("approved", true));
        completeTask(taskService, processInstanceId, "paymentTask", Map.of());

        assertEnded(engine, processInstanceId);
    }

    private static void runMaxCorrectionEscalationScenario(ProcessEngine engine) {
        System.out.println("\n=== 场景五：连续补正三次，终止流程并转人工处理 ===");
        String processInstanceId = startExpense(engine, "EXP-CORRECTION-MAX-001",
                "zhangsan", "lisi", "ceo", "2000", "INVALID-101");

        TaskService taskService = engine.getTaskService();
        completeTask(taskService, processInstanceId, "submitExpense", Map.of());
        completeTask(taskService, processInstanceId, "correctMaterial", Map.of("invoiceNo", "INVALID-102"));
        completeTask(taskService, processInstanceId, "correctMaterial", Map.of("invoiceNo", "INVALID-103"));
        completeTask(taskService, processInstanceId, "correctMaterial", Map.of("invoiceNo", "INVALID-104"));

        assertEnded(engine, processInstanceId);
    }

    private static String startExpense(ProcessEngine engine, String businessKey, String employeeId,
                                       String managerId, String ceoId, String amount, String invoiceNo) {
        RuntimeService runtimeService = engine.getRuntimeService();
        Map<String, Object> variables = new HashMap<>();
        variables.put("employeeId", employeeId);
        variables.put("managerId", managerId);
        variables.put("ceoId", ceoId);
        variables.put("amount", new BigDecimal(amount));
        variables.put("invoiceNo", invoiceNo);

        ProcessInstance processInstance = runtimeService.startProcessInstanceByKey(
                PROCESS_KEY, businessKey, variables);
        System.out.printf("启动流程: businessKey=%s, processInstanceId=%s, amount=%s%n",
                businessKey, processInstance.getId(), amount);
        return processInstance.getId();
    }

    private static void completeTask(TaskService taskService, String processInstanceId,
                                     String taskDefinitionKey, Map<String, Object> variables) {
        Task task = taskService.createTaskQuery()
                .processInstanceId(processInstanceId)
                .taskDefinitionKey(taskDefinitionKey)
                .singleResult();
        if (task == null) {
            throw new IllegalStateException("任务不存在: " + taskDefinitionKey
                    + ", processInstanceId=" + processInstanceId);
        }

        System.out.printf("处理任务: %s [key=%s, assignee=%s]%n",
                task.getName(), task.getTaskDefinitionKey(), task.getAssignee());

        if (variables == null || variables.isEmpty()) {
            taskService.complete(task.getId());
        } else {
            taskService.complete(task.getId(), variables);
        }
    }

    private static void triggerPaymentTimeout(ProcessEngine engine, String processInstanceId) {
        ManagementService managementService = engine.getManagementService();
        Job timerJob = managementService.createTimerJobQuery()
                .processInstanceId(processInstanceId)
                .singleResult();
        if (timerJob == null) {
            throw new IllegalStateException("未找到付款超时定时作业: " + processInstanceId);
        }

        System.out.printf("模拟 48 小时付款超时: timerJobId=%s, dueDate=%s%n",
                timerJob.getId(), timerJob.getDuedate());
        Job executableJob = managementService.moveTimerToExecutableJob(timerJob.getId());
        managementService.executeJob(executableJob.getId());
    }

    private static void assertEnded(ProcessEngine engine, String processInstanceId) {
        boolean ended = engine.getRuntimeService().createProcessInstanceQuery()
                .processInstanceId(processInstanceId)
                .singleResult() == null;
        if (!ended) {
            throw new IllegalStateException("流程未结束: " + processInstanceId);
        }
        System.out.println("流程已结束: " + ended);
    }
}
