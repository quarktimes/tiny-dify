package com.dify.mcp.refund.repository;

import com.dify.mcp.refund.entity.RefundApplication;
import org.springframework.data.jpa.repository.JpaRepository;

public interface RefundRepository extends JpaRepository<RefundApplication, Long> {

    RefundApplication findTopByOrderIdOrderByCreatedAtDesc(String orderId);
}
