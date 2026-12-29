import { useEffect, useState } from 'react';
import {
  addCartItem,
  checkout as checkoutOrder,
  getCart,
  getCurrentAccount,
  login,
  logout,
  registerAccount,
  removeCartItem,
  updateAccount,
  updateCartItem,
  type Account,
  type Cart,
} from './api';
import { AuthPanel } from './AuthPanel';
import { AccountPage } from './pages/AccountPage';
import { AdminPage } from './pages/AdminPage';
import { CartPage, type ShippingAddress } from './pages/CartPage';
import { CatalogPage } from './pages/CatalogPage';
import { OrdersPage } from './pages/OrdersPage';
import {
  PaymentReturnPage,
  paymentReturnOrderId,
} from './pages/PaymentReturnPage';
import { EmptyState, LoadingState } from './ui';

type AppView =
  'shop' | 'cart' | 'orders' | 'account' | 'admin' | 'payment-return';

function currentView(): AppView {
  const route = window.location.hash.replace(/^#\/?/, '').split(/[/?]/)[0];
  if (
    route === 'cart' ||
    route === 'orders' ||
    route === 'account' ||
    route === 'admin' ||
    route === 'payment-return'
  )
    return route;
  return 'shop';
}

function navigateTo(view: AppView) {
  const hash = view === 'shop' ? '#/' : `#/${view}`;
  if (window.location.hash === hash) {
    window.dispatchEvent(new HashChangeEvent('hashchange'));
  } else {
    window.location.hash = hash;
  }
}

function App() {
  const [view, setView] = useState<AppView>(currentView);
  const [account, setAccount] = useState<Account | null>(null);
  const [sessionLoading, setSessionLoading] = useState(true);
  const [showAuth, setShowAuth] = useState(false);
  const [cart, setCart] = useState<Cart | null>(null);
  const [cartLoading, setCartLoading] = useState(false);
  const [message, setMessage] = useState('');

  useEffect(() => {
    const onHashChange = () => setView(currentView());
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, []);

  useEffect(() => {
    let active = true;
    getCurrentAccount()
      .then((result) => {
        if (active) setAccount(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setMessage(
            reason instanceof Error
              ? reason.message
              : 'We could not check your account.',
          );
      })
      .finally(() => {
        if (active) setSessionLoading(false);
      });
    return () => {
      active = false;
    };
  }, []);

  useEffect(() => {
    if (sessionLoading || account || view === 'shop') return;
    setShowAuth(true);
  }, [account, sessionLoading, view]);

  useEffect(() => {
    if (!account) {
      setCart(null);
      return;
    }
    let active = true;
    setCartLoading(true);
    getCart()
      .then((result) => {
        if (active) setCart(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setMessage(
            reason instanceof Error
              ? reason.message
              : 'Your cart could not be loaded.',
          );
      })
      .finally(() => {
        if (active) setCartLoading(false);
      });
    return () => {
      active = false;
    };
  }, [account?.id]);

  async function signIn(email: string, password: string) {
    const signedIn = await login(email, password);
    setAccount(signedIn);
    setShowAuth(false);
    setMessage(`Welcome back, ${signedIn.fullName.split(' ')[0]}.`);
  }

  async function createAccount(
    email: string,
    password: string,
    fullName: string,
  ) {
    await registerAccount(email, password, fullName);
  }

  async function signOut() {
    try {
      await logout();
      setAccount(null);
      setCart(null);
      setMessage('You have signed out.');
      navigateTo('shop');
    } catch (reason) {
      setMessage(
        reason instanceof Error ? reason.message : 'We could not sign you out.',
      );
    }
  }

  async function refreshCart() {
    setCartLoading(true);
    try {
      setCart(await getCart());
    } finally {
      setCartLoading(false);
    }
  }

  async function addToCart(productId: string, quantity: number) {
    const updated = await addCartItem(productId, quantity);
    setCart(updated);
  }

  async function updateItem(productId: string, quantity: number) {
    setCart(await updateCartItem(productId, quantity));
  }

  async function removeItem(productId: string) {
    await removeCartItem(productId);
    await refreshCart();
  }

  async function placeOrder(key: string, address: ShippingAddress) {
    const result = await checkoutOrder(key, address);
    await refreshCart();
    return result;
  }

  async function saveProfile(email: string, fullName: string) {
    const updated = await updateAccount(email, fullName);
    setAccount(updated);
    setMessage('Your profile has been updated.');
    return updated;
  }

  const isAdmin = account?.roles.includes('ADMIN') ?? false;
  const cartItemCount =
    cart?.items.reduce((sum, item) => sum + item.quantity, 0) ?? 0;
  const protectedRoute = view !== 'shop';
  const isProtectedContentReady =
    !protectedRoute || Boolean(account) || sessionLoading;

  return (
    <div className="app-frame">
      <header className="site-header">
        <a
          className="brand-mark"
          href="#/"
          onClick={(event) => {
            event.preventDefault();
            navigateTo('shop');
          }}
        >
          <span className="brand-mark__icon" aria-hidden="true">
            S
          </span>
          <span>Studio Market</span>
        </a>
        <p className="header-caption">Thoughtful finds for daily life</p>
        <nav className="main-nav" aria-label="Main navigation">
          <button
            className={
              view === 'shop'
                ? 'main-nav__link main-nav__link--active'
                : 'main-nav__link'
            }
            type="button"
            aria-current={view === 'shop' ? 'page' : undefined}
            onClick={() => navigateTo('shop')}
          >
            Shop
          </button>
          {account && (
            <>
              <button
                className={
                  view === 'cart'
                    ? 'main-nav__link main-nav__link--active'
                    : 'main-nav__link'
                }
                type="button"
                aria-current={view === 'cart' ? 'page' : undefined}
                onClick={() => navigateTo('cart')}
              >
                Cart{' '}
                <span
                  className="nav-count"
                  aria-label={`${cartItemCount} items`}
                >
                  {cartItemCount}
                </span>
              </button>
              <button
                className={
                  view === 'orders'
                    ? 'main-nav__link main-nav__link--active'
                    : 'main-nav__link'
                }
                type="button"
                aria-current={view === 'orders' ? 'page' : undefined}
                onClick={() => navigateTo('orders')}
              >
                Orders
              </button>
              <button
                className={
                  view === 'account'
                    ? 'main-nav__link main-nav__link--active'
                    : 'main-nav__link'
                }
                type="button"
                aria-current={view === 'account' ? 'page' : undefined}
                onClick={() => navigateTo('account')}
              >
                Account
              </button>
              {isAdmin && (
                <button
                  className={
                    view === 'admin'
                      ? 'main-nav__link main-nav__link--active'
                      : 'main-nav__link'
                  }
                  type="button"
                  aria-current={view === 'admin' ? 'page' : undefined}
                  onClick={() => navigateTo('admin')}
                >
                  Admin
                </button>
              )}
              <button
                className="button button--quiet button--small nav-signout"
                type="button"
                onClick={() => void signOut()}
              >
                Sign out
              </button>
            </>
          )}
          {!account && !sessionLoading && (
            <button
              className="button button--primary button--small"
              type="button"
              onClick={() => setShowAuth(true)}
            >
              Sign in
            </button>
          )}
          {sessionLoading && (
            <span className="nav-session" role="status">
              Checking account…
            </span>
          )}
        </nav>
      </header>

      {message && (
        <div className="app-message" role="status">
          <span>{message}</span>
          <button
            type="button"
            aria-label="Dismiss message"
            onClick={() => setMessage('')}
          >
            ×
          </button>
        </div>
      )}

      {view === 'shop' && (
        <CatalogPage
          isSignedIn={Boolean(account)}
          onRequireSignIn={() => setShowAuth(true)}
          onAddToCart={addToCart}
        />
      )}
      {view === 'cart' &&
        (isProtectedContentReady ? (
          account ? (
            <CartPage
              cart={cart}
              loading={cartLoading}
              onRefresh={refreshCart}
              onUpdate={updateItem}
              onRemove={removeItem}
              onCheckout={placeOrder}
              onGoToOrders={() => navigateTo('orders')}
            />
          ) : (
            <LoadingState label="Checking your account…" />
          )
        ) : (
          <LoadingState label="Checking your account…" />
        ))}
      {view === 'orders' &&
        (account ? (
          <OrdersPage />
        ) : (
          <LoadingState label="Checking your account…" />
        ))}
      {view === 'payment-return' &&
        (account ? (
          <PaymentReturnPage
            orderId={paymentReturnOrderId()}
            onGoToOrders={() => navigateTo('orders')}
          />
        ) : (
          <LoadingState label="Checking your account…" />
        ))}
      {view === 'account' &&
        (account ? (
          <AccountPage account={account} onSave={saveProfile} />
        ) : (
          <LoadingState label="Checking your account…" />
        ))}
      {view === 'admin' &&
        (isAdmin ? (
          <AdminPage />
        ) : account ? (
          <main className="page-shell">
            <EmptyState
              title="Admin access required."
              description="This workspace is available to administrators only."
              action={
                <button
                  className="button button--quiet"
                  type="button"
                  onClick={() => navigateTo('shop')}
                >
                  Return to the shop
                </button>
              }
            />
          </main>
        ) : (
          <LoadingState label="Checking your account…" />
        ))}

      <footer className="site-footer">
        <span>Studio Market</span>
        <span>Made for the everyday.</span>
      </footer>
      {showAuth && (
        <AuthPanel
          onClose={() => setShowAuth(false)}
          onLogin={signIn}
          onRegister={createAccount}
        />
      )}
    </div>
  );
}

export default App;
