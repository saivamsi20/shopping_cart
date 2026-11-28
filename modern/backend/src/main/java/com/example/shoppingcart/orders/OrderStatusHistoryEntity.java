package com.example.shoppingcart.orders;

import com.example.shoppingcart.common.persistence.AuditedEntity;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import java.util.UUID;

@Entity
@Table(name = "order_status_history")
public class OrderStatusHistoryEntity extends AuditedEntity {
  @ManyToOne(fetch = FetchType.LAZY, optional = false)
  @JoinColumn(name = "order_id", nullable = false)
  private OrderEntity order;

  @Enumerated(EnumType.STRING)
  @Column(name = "from_status", length = 32)
  private OrderStatus fromStatus;

  @Enumerated(EnumType.STRING)
  @Column(name = "to_status", nullable = false, length = 32)
  private OrderStatus toStatus;

  @Column(name = "changed_by_user_id", columnDefinition = "uuid")
  private UUID changedByUserId;

  @Enumerated(EnumType.STRING)
  @Column(name = "change_source", nullable = false, length = 16)
  private OrderStatusChangeSource changeSource;

  protected OrderStatusHistoryEntity() {}

  public OrderStatusHistoryEntity(
      OrderEntity order,
      OrderStatus fromStatus,
      OrderStatus toStatus,
      UUID changedByUserId,
      OrderStatusChangeSource changeSource) {
    this.order = order;
    this.fromStatus = fromStatus;
    this.toStatus = toStatus;
    this.changedByUserId = changedByUserId;
    this.changeSource = changeSource;
  }

  public OrderEntity getOrder() {
    return order;
  }

  public OrderStatus getFromStatus() {
    return fromStatus;
  }

  public OrderStatus getToStatus() {
    return toStatus;
  }

  public UUID getChangedByUserId() {
    return changedByUserId;
  }

  public OrderStatusChangeSource getChangeSource() {
    return changeSource;
  }
}
