import { useEffect, useMemo, useState, type FormEvent } from 'react';
import type { Cart, CheckoutResult } from '../api';
import {
  EmptyState,
  ErrorNotice,
  formatPrice,
  PageHeading,
  StatusBadge,
} from '../ui';

function newIdempotencyKey() {
  return typeof crypto !== 'undefined' && 'randomUUID' in crypto
    ? crypto.randomUUID()
    : `${Date.now()}-${Math.random().toString(16).slice(2)}`;
}

export function CartPage({
  cart,
  loading,
  onRefresh,
  onUpdate,
  onRemove,
  onCheckout,
  onGoToOrders,
}: {
  cart: Cart | null;
  loading: boolean;
  onRefresh: () => Promise<void>;
  onUpdate: (productId: string, quantity: number) => Promise<void>;
  onRemove: (productId: string) => Promise<void>;
  onCheckout: (
    key: string,
    address: ShippingAddress,
  ) => Promise<CheckoutResult>;
  onGoToOrders: () => void;
}) {
  const [quantities, setQuantities] = useState<Record<string, number>>({});
  const [busyId, setBusyId] = useState('');
  const [checkingOut, setCheckingOut] = useState(false);
  const [checkoutOpen, setCheckoutOpen] = useState(false);
  const [confirmation, setConfirmation] = useState<CheckoutResult | null>(null);
  const [error, setError] = useState('');

  useEffect(() => {
    setQuantities(
      Object.fromEntries(
        (cart?.items ?? []).map((item) => [item.productId, item.quantity]),
      ),
    );
  }, [cart]);

  const subtotal = useMemo(
    () => cart?.items.reduce((sum, item) => sum + item.lineTotal, 0) ?? 0,
    [cart],
  );
  const currencies = new Set(cart?.items.map((item) => item.currency) ?? []);
  const isSingleCurrency = currencies.size <= 1;
  const currency = cart?.items[0]?.currency ?? 'INR';
  const canCheckout = Boolean(
    cart?.items.length &&
    cart.items.every((item) => item.purchasable && item.stockSufficient),
  );

  async function updateItem(productId: string) {
    setBusyId(productId);
    setError('');
    try {
      await onUpdate(
        productId,
        Math.max(1, Math.min(999, quantities[productId] || 1)),
      );
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'The cart could not be updated.',
      );
    } finally {
      setBusyId('');
    }
  }

  async function removeItem(productId: string) {
    setBusyId(productId);
    setError('');
    try {
      await onRemove(productId);
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'The item could not be removed.',
      );
    } finally {
      setBusyId('');
    }
  }

  if (confirmation) {
    const paymentFailed = confirmation.paymentStatus === 'FAILED';
    const paymentReview = confirmation.paymentStatus === 'REFUND_REQUIRED';
    const paymentPending = confirmation.paymentStatus === 'PENDING';
    return (
      <main className="page-shell">
        <section
          className="confirmation-card"
          aria-labelledby="order-confirmation-title"
        >
          <span className="confirmation-mark" aria-hidden="true">
            {paymentPending || paymentReview ? '…' : paymentFailed ? '!' : '✓'}
          </span>
          <p className="eyebrow">
            {paymentPending
              ? 'Payment pending'
              : paymentReview
                ? 'Payment review'
                : paymentFailed
                  ? 'Payment failed'
                  : 'Order placed'}
          </p>
          <h1 id="order-confirmation-title">
            {paymentPending
              ? 'Complete payment to confirm your order.'
              : paymentReview
                ? 'We are reviewing your payment.'
                : paymentFailed
                  ? 'Payment could not be completed.'
                  : 'Thank you, your order is in.'}
          </h1>
          <p className="confirmation-card__lead">
            {paymentPending
              ? 'Your stock is reserved while you pay. We confirm the order after the payment provider verifies payment.'
              : paymentReview
                ? 'Payment reached the provider, but stock could not be confirmed. Support must review the payment and arrange a refund if needed.'
                : paymentFailed
                  ? 'No payment was confirmed. Your cart remains available so you can try checkout again.'
                  : 'We’ve saved your order details. You can check its progress in your order history.'}
          </p>
          <div className="confirmation-summary">
            <span>Order number</span>
            <strong>{confirmation.orderId}</strong>
            <span>Status</span>
            <StatusBadge status={confirmation.orderStatus} />
            <span>Order total</span>
            <strong>
              {formatPrice(confirmation.totalAmount, confirmation.currency)}
            </strong>
          </div>
          {paymentPending && confirmation.checkoutUrl && (
            <a
              className="button button--primary"
              href={confirmation.checkoutUrl}
            >
              Continue to secure payment
            </a>
          )}
          <button
            className="button button--quiet"
            type="button"
            onClick={onGoToOrders}
          >
            View your orders
          </button>
        </section>
      </main>
    );
  }

  return (
    <main className="page-shell">
      <PageHeading
        eyebrow="Your bag"
        title="A few good things."
        description="Your cart is saved to your account and stays with you when you come back."
        action={
          <button
            className="button button--quiet"
            type="button"
            onClick={() => void onRefresh()}
          >
            Refresh cart
          </button>
        }
      />
      {error && <ErrorNotice message={error} />}
      {loading ? (
        <div className="loading-state" role="status">
          Loading your cart…
        </div>
      ) : !cart?.items.length ? (
        <EmptyState
          title="Your cart is taking a little break."
          description="Browse the collection and add something useful when you find it."
          action={
            <a className="button button--primary" href="#/">
              Browse the collection
            </a>
          }
        />
      ) : (
        <div className="cart-layout">
          <section className="cart-items" aria-label="Cart items">
            {cart.items.map((item) => (
              <article className="cart-line" key={item.productId}>
                <div className="cart-line__art" aria-hidden="true">
                  <span>{item.name.slice(0, 1).toUpperCase()}</span>
                </div>
                <div className="cart-line__main">
                  <a
                    href={`#/products/${encodeURIComponent(item.slug)}`}
                    className="cart-line__name"
                  >
                    {item.name}
                  </a>
                  <p>{formatPrice(item.unitPrice, item.currency)} each</p>
                  {!item.purchasable ? (
                    <span className="stock-note stock-note--error">
                      This item is no longer available.
                    </span>
                  ) : !item.stockSufficient ? (
                    <span className="stock-note stock-note--error">
                      Only {item.availableQuantity} available. Change the
                      quantity to continue.
                    </span>
                  ) : (
                    <span className="stock-note">
                      {item.availableQuantity} available
                    </span>
                  )}
                  <div className="cart-line__controls">
                    <label className="field field--compact">
                      <span>Quantity</span>
                      <input
                        type="number"
                        min={1}
                        max={999}
                        value={quantities[item.productId] ?? item.quantity}
                        onChange={(event) =>
                          setQuantities((current) => ({
                            ...current,
                            [item.productId]: Number(event.target.value),
                          }))
                        }
                      />
                    </label>
                    <button
                      className="text-button"
                      type="button"
                      disabled={busyId === item.productId}
                      onClick={() => void updateItem(item.productId)}
                    >
                      Update
                    </button>
                    <button
                      className="text-button text-button--muted"
                      type="button"
                      disabled={busyId === item.productId}
                      onClick={() => void removeItem(item.productId)}
                    >
                      Remove
                    </button>
                  </div>
                </div>
                <strong className="cart-line__total">
                  {formatPrice(item.lineTotal, item.currency)}
                </strong>
              </article>
            ))}
          </section>

          <aside className="order-summary">
            <p className="section-kicker">At a glance</p>
            <h2>Order summary</h2>
            <div className="summary-row">
              <span>Items</span>
              <strong>
                {cart.items.reduce((sum, item) => sum + item.quantity, 0)}
              </strong>
            </div>
            <div className="summary-row">
              <span>Estimated subtotal</span>
              <strong>
                {isSingleCurrency
                  ? formatPrice(subtotal, currency)
                  : 'See item totals'}
              </strong>
            </div>
            <p className="summary-note">
              Shipping and final prices are confirmed by the server at checkout.
            </p>
            {!canCheckout && (
              <p className="notice notice--warning">
                Update your quantities or remove unavailable items before
                checkout.
              </p>
            )}
            {!checkoutOpen ? (
              <button
                className="button button--primary button--wide"
                type="button"
                disabled={!canCheckout}
                onClick={() => {
                  setError('');
                  setCheckoutOpen(true);
                }}
              >
                Continue to checkout
              </button>
            ) : (
              <CheckoutForm
                busy={checkingOut}
                error={error}
                onCancel={() => setCheckoutOpen(false)}
                onSubmit={async (key, address) => {
                  setCheckingOut(true);
                  setError('');
                  try {
                    const result = await onCheckout(key, address);
                    setConfirmation(result);
                    setCheckoutOpen(false);
                  } catch (reason) {
                    setError(
                      reason instanceof Error
                        ? reason.message
                        : 'Checkout could not be completed.',
                    );
                  } finally {
                    setCheckingOut(false);
                  }
                }}
              />
            )}
            <p className="demo-payment-note">
              Payment details are entered on the configured payment provider’s
              page. This site does not request or store card details.
            </p>
          </aside>
        </div>
      )}
    </main>
  );
}

export type ShippingAddress = {
  recipient: string;
  addressLine1: string;
  addressLine2: string;
  city: string;
  region: string;
  postalCode: string;
  countryCode: string;
};

function CheckoutForm({
  busy,
  error,
  onCancel,
  onSubmit,
}: {
  busy: boolean;
  error: string;
  onCancel: () => void;
  onSubmit: (idempotencyKey: string, address: ShippingAddress) => Promise<void>;
}) {
  const [address, setAddress] = useState<ShippingAddress>({
    recipient: '',
    addressLine1: '',
    addressLine2: '',
    city: '',
    region: '',
    postalCode: '',
    countryCode: 'IN',
  });
  const [idempotencyKey, setIdempotencyKey] = useState(newIdempotencyKey);

  function updateAddress(field: keyof ShippingAddress, value: string) {
    setAddress((current) => ({ ...current, [field]: value }));
    setIdempotencyKey(newIdempotencyKey());
  }

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    void onSubmit(idempotencyKey, address);
  }

  return (
    <form className="checkout-form form-stack" onSubmit={submit}>
      <div className="checkout-form__heading">
        <h3>Where should we send it?</h3>
        <p>
          Enter your shipping address. Prices and stock are checked again when
          you place the order.
        </p>
      </div>
      <label className="field">
        <span>Recipient</span>
        <input
          required
          maxLength={120}
          autoComplete="name"
          value={address.recipient}
          onChange={(event) => updateAddress('recipient', event.target.value)}
        />
      </label>
      <label className="field">
        <span>Address line 1</span>
        <input
          required
          maxLength={200}
          autoComplete="address-line1"
          value={address.addressLine1}
          onChange={(event) =>
            updateAddress('addressLine1', event.target.value)
          }
        />
      </label>
      <label className="field">
        <span>
          Address line 2 <small>Optional</small>
        </span>
        <input
          maxLength={200}
          autoComplete="address-line2"
          value={address.addressLine2}
          onChange={(event) =>
            updateAddress('addressLine2', event.target.value)
          }
        />
      </label>
      <div className="form-grid form-grid--two">
        <label className="field">
          <span>City</span>
          <input
            required
            maxLength={120}
            autoComplete="address-level2"
            value={address.city}
            onChange={(event) => updateAddress('city', event.target.value)}
          />
        </label>
        <label className="field">
          <span>State or region</span>
          <input
            required
            maxLength={120}
            autoComplete="address-level1"
            value={address.region}
            onChange={(event) => updateAddress('region', event.target.value)}
          />
        </label>
        <label className="field">
          <span>Postal code</span>
          <input
            required
            maxLength={32}
            autoComplete="postal-code"
            value={address.postalCode}
            onChange={(event) =>
              updateAddress('postalCode', event.target.value)
            }
          />
        </label>
        <label className="field">
          <span>Country code</span>
          <input
            required
            minLength={2}
            maxLength={2}
            autoComplete="country"
            value={address.countryCode}
            onChange={(event) =>
              updateAddress('countryCode', event.target.value.toUpperCase())
            }
          />
        </label>
      </div>
      {error && <ErrorNotice message={error} />}
      <div className="form-actions form-actions--split">
        <button
          className="button button--quiet"
          type="button"
          onClick={onCancel}
        >
          Back to cart
        </button>
        <button
          className="button button--primary"
          type="submit"
          disabled={busy}
        >
          {busy ? 'Placing order…' : 'Place demo order'}
        </button>
      </div>
    </form>
  );
}
