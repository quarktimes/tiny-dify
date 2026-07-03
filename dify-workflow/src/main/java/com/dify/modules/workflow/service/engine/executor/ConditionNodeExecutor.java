package com.dify.modules.workflow.service.engine.executor;

import com.dify.modules.workflow.service.engine.executor.NodeConfigDef.ConditionNodeConfig;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

/**
 * 条件分支节点执行器。
 * <p>
 * 支持两种模式：
 * 1. 比较模式：用 ==、!= 运算符求值，结果 true/false
 * 2. 直通模式：表达式无运算符时，将变量原始值作为结果（如"售前"/"售后"/"技术支持"）
 * <p>
 * 结果写入 ctx，变量名由 config.outputVariable 指定，默认 "_condition_result"。
 */
@Slf4j
@Component("workflowConditionNodeExecutor")
public class ConditionNodeExecutor implements NodeExecutor {

    @Override
    public String nodeType() {
        return "CONDITION";
    }

    @Override
    public void execute(WorkflowNode node, NodeConfigDef config, ExecutionContext ctx) throws Exception {
        ConditionNodeConfig condConfig = (ConditionNodeConfig) config;

        // 1. 解析表达式中的模板变量
        String rawExpr = condConfig.expression();
        String resolved = ctx.resolve(rawExpr);
        if (resolved == null || resolved.isBlank()) {
            throw new IllegalArgumentException("条件表达式为空: " + rawExpr);
        }

        String result;
        String trimmed = resolved.trim();

        // 2. 求值：无运算符时直通，有运算符时布尔求值
        if (hasComparisonOperator(trimmed)) {
            result = String.valueOf(evaluate(trimmed));
        } else {
            result = trimmed;
        }

        // 3. 写入上下文
        String outputVar = condConfig.outputVariable() != null ? condConfig.outputVariable() : "_condition_result";
        ctx.set(node.getNodeKey(), outputVar, result);

        log.debug("[workflow] condition node '{}': expr='{}' → {}", node.getName(), rawExpr, result);
    }

    private boolean hasComparisonOperator(String expr) {
        return expr.contains("==") || expr.contains("!=");
    }

    /**
     * 求值条件表达式。
     * 支持：== 比较、!= 比较、字面量 true/false。
     */
    private boolean evaluate(String expr) {
        // 字面量 true/false
        if ("true".equalsIgnoreCase(expr)) return true;
        if ("false".equalsIgnoreCase(expr)) return false;

        // == 比较
        int eqIdx = expr.indexOf("==");
        if (eqIdx > 0) {
            String left = expr.substring(0, eqIdx).trim();
            String right = expr.substring(eqIdx + 2).trim();
            right = stripQuotes(right);
            return left.equals(right);
        }

        // != 比较
        int neqIdx = expr.indexOf("!=");
        if (neqIdx > 0) {
            String left = expr.substring(0, neqIdx).trim();
            String right = expr.substring(neqIdx + 2).trim();
            right = stripQuotes(right);
            return !left.equals(right);
        }

        // 非空字符串视为 true（有值）
        return !expr.isEmpty();
    }

    private String stripQuotes(String s) {
        if (s.startsWith("\"") && s.endsWith("\"") && s.length() >= 2) {
            return s.substring(1, s.length() - 1);
        }
        if (s.startsWith("'") && s.endsWith("'") && s.length() >= 2) {
            return s.substring(1, s.length() - 1);
        }
        return s;
    }
}
