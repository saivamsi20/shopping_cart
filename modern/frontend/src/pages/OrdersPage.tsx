import { useEffect, useState } from 'react';
import {
  getOrder,
  getOrders,
  type OrderDetail,
  type OrderSummary,
  type PageResponse,
} from '../api';
import {
  EmptyState,
  ErrorNotice,
  formatDate,
  formatPrice,
  LoadingState,
  PageHeading,
  StatusBadge,
} from '../ui';

export function OrdersPage() {
  const [page, setPage] = useState(0);
  const [orders, setOrders] = useState<PageResponse<OrderSummary> | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selectedId, setSelectedId] = useState('');
  const [detail, setDetail] = useState<OrderDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');
  const [reloadCount, setReloadCount] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    getOrders(page)
      .then((result) => {
        if (active) setOrders(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setError(
            reason instanceof Error
              ? reason.message
              : 'Your orders could not be loaded.',
          );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [page, reloadCount]);

  useEffect(() => {
    if (!selectedId) {
      setDetail(null);
      return;
    }
    let active = true;
    setDetailLoading(true);
    setDetailError('');
    getOrder(selectedId)
      .then((result) => {
        if (active) setDetail(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setDetailError(
            reason instanceof Error
              ? reason.message
              : 'Order details could not be loaded.',
          );
      })
      .finally(() => {
        if (active) setDetailLoading(false);
      });
    return () => {
      active = false;
    };
  }, [selectedId]);

  return (
    <main className="page-shell">
      <PageHeading
        eyebrow="Your orders"
        title="Good things, on their way."
        description="Review past purchases and follow each order’s latest status."
      />
      {error && (
        <ErrorNotice
          message={error}
          onRetry={() => setReloadCount((count) => count + 1)}
        />
      )}
      {loading ? (
        <LoadingState label="Loading your order history…" />
      ) : !orders?.content.length ? (
        <EmptyState
          title="No orders yet."
          description="When you place an order, its details and status will appear here."
          action={
            <a className="button button--primary" href="#/">
              Browse the collection
            </a>
          }
        />
      ) : (
        <div className="orders-layout">
          <section className="orders-list" aria-label="Order history">
            {orders.content.map((order) => (
              <button
                className={`order-row${selectedId === order.orderId ? ' order-row--selected' : ''}`}
                type="button"
                key={order.orderId}
                aria-pressed={selectedId === order.orderId}
                onClick={() => setSelectedId(order.orderId)}
              >
                <span className="order-row__top">
                  <span className="order-number">
                    #{order.orderId.slice(0, 8).toUpperCase()}
                  </span>
                  <StatusBadge status={order.orderStatus} />
                </span>
                <span className="order-row__bottom">
                  <span>
                    {formatDate(order.createdAt)} · {order.itemCount}{' '}
                    {order.itemCount === 1 ? 'item' : 'items'}
                  </span>
                  <strong>
                    {formatPrice(order.totalAmount, order.currency)}
                  </strong>
                </span>
              </button>
            ))}
            <nav
              className="pagination pagination--left"
              aria-label="Order pages"
            >
              <button
                className="button button--quiet"
                type="button"
                disabled={page === 0}
                onClick={() => setPage((value) => Math.max(0, value - 1))}
              >
                Previous
              </button>
              <span>
                Page {page + 1} of {Math.max(orders.totalPages, 1)}
              </span>
              <button
                className="button button--quiet"
                type="button"
                disabled={!orders.hasNext}
                onClick={() => setPage((value) => value + 1)}
              >
                Next
              </button>
            </nav>
          </section>
          <section
            className="order-detail-panel"
            aria-label="Selected order details"
          >
            {!selectedId ? (
              <EmptyState
                title="Choose an order"
                description="Select an order to see its items, delivery address, and status history."
              />
            ) : detailLoading ? (
              <LoadingState label="Loading order details…" />
            ) : detailError ? (
              <ErrorNotice message={detailError} />
            ) : detail ? (
              <OrderDetails order={detail} />
            ) : null}
          </section>
        </div>
      )}
    </main>
  );
}

function OrderDetails({ order }: { order: OrderDetail }) {
  return (
    <>
      <div className="order-detail-heading">
        <div>
          <p className="section-kicker">Order details</p>
          <h2>#{order.orderId.slice(0, 8).toUpperCase()}</h2>
        </div>
        <StatusBadge status={order.orderStatus} />
      </div>
      <p className="order-detail-date">Placed {formatDate(order.createdAt)}</p>
      <div className="order-timeline" aria-label="Order status history">
        {order.statusHistory.map((entry, index) => (
          <div
            className="timeline-item"
            key={`${entry.toStatus}-${entry.changedAt}`}
          >
            <span
              className={`timeline-mark${index === order.statusHistory.length - 1 ? ' timeline-mark--current' : ''}`}
              aria-hidden="true"
            />
            <div>
              <strong>
                {entry.toStatus.replaceAll('_', ' ').toLowerCase()}
              </strong>
              <span>{formatDate(entry.changedAt)}</span>
            </div>
          </div>
        ))}
      </div>
      <div className="order-detail-section">
        <h3>Items</h3>
        {order.items.map((item) => (
          <div className="order-item" key={`${item.sku}-${item.productName}`}>
            <span>
              <strong>{item.productName}</strong>
              <small>
                Qty {item.quantity} ·{' '}
                {formatPrice(item.unitPrice, order.currency)} each
              </small>
            </span>
            <strong>{formatPrice(item.lineTotal, order.currency)}</strong>
          </div>
        ))}
      </div>
      <div className="order-detail-section">
        <h3>Shipping to</h3>
        <address className="shipping-address">
          <strong>{order.shippingAddress.recipient}</strong>
          <span>{order.shippingAddress.addressLine1}</span>
          {order.shippingAddress.addressLine2 && (
            <span>{order.shippingAddress.addressLine2}</span>
          )}
          <span>
            {order.shippingAddress.city}, {order.shippingAddress.region}{' '}
            {order.shippingAddress.postalCode}
          </span>
          <span>{order.shippingAddress.countryCode}</span>
        </address>
      </div>
      <div className="order-total-lines">
        <div>
          <span>Subtotal</span>
          <strong>{formatPrice(order.subtotal, order.currency)}</strong>
        </div>
        <div>
          <span>Shipping</span>
          <strong>{formatPrice(order.shippingAmount, order.currency)}</strong>
        </div>
        <div>
          <span>Payment</span>
          <StatusBadge status={order.paymentStatus} />
        </div>
        <div className="order-total-lines__grand">
          <span>Total</span>
          <strong>{formatPrice(order.totalAmount, order.currency)}</strong>
        </div>
      </div>
    </>
  );
}
