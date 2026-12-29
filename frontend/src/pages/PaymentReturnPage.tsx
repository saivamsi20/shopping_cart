import { useEffect, useState } from 'react';
import { getOrder, type OrderDetail } from '../api';
import { ErrorNotice, formatPrice, PageHeading, StatusBadge } from '../ui';

export function PaymentReturnPage({
  orderId,
  onGoToOrders,
}: {
  orderId: string | null;
  onGoToOrders: () => void;
}) {
  const [order, setOrder] = useState<OrderDetail | null>(null);
  const [error, setError] = useState('');
  const [refreshCount, setRefreshCount] = useState(0);

  useEffect(() => {
    if (!orderId) return;
    const requestedOrderId = orderId;
    let active = true;
    let attempts = 0;
    let timer: ReturnType<typeof setTimeout> | undefined;

    async function refresh() {
      try {
        const current = await getOrder(requestedOrderId);
        if (!active) return;
        setOrder(current);
        setError('');
        if (current.orderStatus === 'PENDING_PAYMENT' && attempts < 20) {
          attempts += 1;
          timer = setTimeout(() => void refresh(), 3000);
        }
      } catch (reason) {
        if (!active) return;
        setError(
          reason instanceof Error
            ? reason.message
            : 'The payment status could not be loaded.',
        );
      }
    }

    void refresh();
    return () => {
      active = false;
      if (timer) clearTimeout(timer);
    };
  }, [orderId, refreshCount]);

  if (!orderId) {
    return (
      <main className="page-shell">
        <ErrorNotice message="We could not identify the order from the payment return." />
        <button className="button button--primary" onClick={onGoToOrders}>
          View your orders
        </button>
      </main>
    );
  }

  const paymentPending = order?.orderStatus === 'PENDING_PAYMENT';
  return (
    <main className="page-shell">
      <PageHeading
        eyebrow="Payment status"
        title={paymentPending ? 'Checking your payment.' : 'Payment update'}
        description={
          paymentPending
            ? 'We are waiting for the payment provider’s signed confirmation. This page checks for updates automatically.'
            : 'The order status below comes from your account, not from the payment return URL.'
        }
      />
      {error && (
        <ErrorNotice
          message={error}
          onRetry={() => setRefreshCount((count) => count + 1)}
        />
      )}
      {order && (
        <section className="confirmation-card" aria-live="polite">
          <p className="eyebrow">
            Order #{order.orderId.slice(0, 8).toUpperCase()}
          </p>
          <div className="confirmation-summary">
            <span>Order status</span>
            <StatusBadge status={order.orderStatus} />
            <span>Payment status</span>
            <StatusBadge status={order.paymentStatus} />
            <span>Total</span>
            <strong>{formatPrice(order.totalAmount, order.currency)}</strong>
          </div>
          {order.orderStatus === 'PAYMENT_REVIEW' && (
            <p role="alert">
              Payment was received, but stock could not be confirmed. Support
              must review the payment and arrange a refund if needed.
            </p>
          )}
          {paymentPending && (
            <button
              className="button button--quiet"
              type="button"
              onClick={() => setRefreshCount((count) => count + 1)}
            >
              Check status now
            </button>
          )}
          <button
            className="button button--primary"
            type="button"
            onClick={onGoToOrders}
          >
            View your orders
          </button>
        </section>
      )}
    </main>
  );
}

export function paymentReturnOrderId() {
  const query = new URLSearchParams(window.location.search);
  if (query.has('orderId')) return query.get('orderId');
  const hashQuery = window.location.hash.split('?')[1] ?? '';
  return new URLSearchParams(hashQuery).get('orderId');
}
