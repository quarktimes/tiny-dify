package com.dify.mcp.refund.service;

import com.dify.mcp.refund.entity.RefundApplication;
import com.dify.mcp.refund.repository.RefundRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

@Service
public class RefundService {

    private static final Set<String> ACTIVE_STATUSES = Set.of("PENDING", "APPROVED", "PROCESSING");
    private static final BigDecimal MAX_REFUND_AMOUNT = new BigDecimal("50000.00");

    private final RefundRepository repository;

    public RefundService(RefundRepository repository) {
        this.repository = repository;
    }

    /**
     * 查订单是否在退款期内。
     * 一期简化：没有接入订单系统，默认可退，只检查是否已有进行中的申请。
     */
    public Map<String, Object> checkEligibility(String orderId) {
        Map<String, Object> result = new LinkedHashMap<>();
        result.put("orderId", orderId);

        RefundApplication last = repository.findTopByOrderIdOrderByCreatedAtDesc(orderId);
        if (last != null && ACTIVE_STATUSES.contains(last.getStatus())) {
            result.put("eligible", false);
            result.put("reason", "该订单已有进行中的退款申请，编号：" + last.getId()
                    + "，当前状态：" + statusLabel(last.getStatus()));
            result.put("activeRefundId", last.getId());
            return result;
        }

        // 已退过款的不可再退
        if (last != null && "COMPLETED".equals(last.getStatus())) {
            result.put("eligible", false);
            result.put("reason", "该订单已完成退款，不可重复申请");
            return result;
        }

        result.put("eligible", true);
        result.put("reason", "符合退款条件");
        result.put("deadline", "签收后 7 天内");
        result.put("amount", MAX_REFUND_AMOUNT);
        return result;
    }

    /**
     * 提交退款申请（无 userId，使用默认值）。
     */
    @Transactional
    public Map<String, Object> submitRefund(String orderId, BigDecimal amount, String reason) {
        return submitRefund(orderId, "anonymous", amount, reason);
    }

    /**
     * 提交退款申请。
     */
    @Transactional
    public Map<String, Object> submitRefund(String orderId, String userId,
                                            BigDecimal amount, String reason) {
        // 重复申请检查
        RefundApplication last = repository.findTopByOrderIdOrderByCreatedAtDesc(orderId);
        if (last != null && ACTIVE_STATUSES.contains(last.getStatus())) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("submitted", false);
            result.put("message", "该订单已有进行中的退款申请，编号：" + last.getId()
                    + "，当前状态：" + statusLabel(last.getStatus()));
            result.put("activeRefundId", last.getId());
            return result;
        }

        RefundApplication app = new RefundApplication();
        app.setOrderId(orderId);
        app.setUserId(userId);
        app.setAmount(amount);
        app.setReason(reason);
        app.setStatus("PENDING");
        repository.save(app);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("submitted", true);
        result.put("refundId", app.getId());
        result.put("orderId", orderId);
        result.put("status", "PENDING");
        result.put("statusLabel", "等待审核");
        result.put("submittedAt", app.getCreatedAt().toString());
        result.put("estimatedDays", 3);
        result.put("message", "退款申请已提交，预计 " + 3 + " 个工作日内完成审核");
        return result;
    }

    /**
     * 查询退款状态。
     */
    public Map<String, Object> getStatus(String orderId) {
        RefundApplication app = repository.findTopByOrderIdOrderByCreatedAtDesc(orderId);

        if (app == null) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("found", false);
            result.put("message", "该订单没有找到退款申请记录");
            return result;
        }

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("found", true);
        result.put("refundId", app.getId());
        result.put("orderId", app.getOrderId());
        result.put("amount", app.getAmount());
        result.put("reason", app.getReason());
        result.put("status", app.getStatus());
        result.put("statusLabel", statusLabel(app.getStatus()));
        result.put("submittedAt", app.getCreatedAt().toString());

        if (app.getRejectReason() != null) {
            result.put("rejectReason", app.getRejectReason());
        }

        return result;
    }

    /**
     * 撤销退款申请。只有 PENDING 状态可以撤销。
     */
    @Transactional
    public Map<String, Object> cancelRefund(Long refundId) {
        Optional<RefundApplication> opt = repository.findById(refundId);
        if (opt.isEmpty()) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("cancelled", false);
            result.put("message", "退款申请不存在");
            return result;
        }

        RefundApplication app = opt.get();

        if (!"PENDING".equals(app.getStatus())) {
            Map<String, Object> result = new LinkedHashMap<>();
            result.put("cancelled", false);
            result.put("message", "退款已在处理中，无法撤销（当前状态：" + statusLabel(app.getStatus()) + "）");
            result.put("status", app.getStatus());
            return result;
        }

        app.setStatus("REJECTED");
        app.setRejectReason("用户主动撤销");
        repository.save(app);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("cancelled", true);
        result.put("refundId", app.getId());
        result.put("orderId", app.getOrderId());
        result.put("message", "退款申请已撤销");
        return result;
    }

    // ========== 辅助方法 ==========

    private String statusLabel(String status) {
        return switch (status) {
            case "PENDING" -> "等待审核";
            case "APPROVED" -> "审核通过";
            case "PROCESSING" -> "退款处理中";
            case "COMPLETED" -> "退款已完成";
            case "REJECTED" -> "审核未通过";
            default -> status;
        };
    }
}
