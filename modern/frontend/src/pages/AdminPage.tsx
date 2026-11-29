import { useEffect, useState, type FormEvent } from 'react';
import {
  archiveAdminProduct,
  deleteProductImage,
  getAdminCategories,
  getAdminOrders,
  getAdminProducts,
  getAdminOrder,
  getFailedNotifications,
  getInventory,
  saveAdminProduct,
  updateInventory,
  updateOrderStatus,
  uploadProductImage,
  type AdminCategory,
  type AdminProduct,
  type FailedNotificationPage,
  type Inventory,
  type OrderDetail,
  type OrderSummary,
  type PageResponse,
  type ProductAttribute,
  type ProductImage,
  type ProductUpsert,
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

type AdminTab = 'products' | 'orders' | 'notifications';

export function AdminPage() {
  const [tab, setTab] = useState<AdminTab>('products');
  const [message, setMessage] = useState('');

  return (
    <main className="page-shell admin-shell">
      <PageHeading
        eyebrow="Studio Market · Admin"
        title="The shop, in good hands."
        description="Manage the catalog, keep an eye on stock, and move orders along."
      />
      {message && (
        <div
          className="notice notice--success notice--dismissable"
          role="status"
        >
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
      <nav className="admin-tabs" aria-label="Admin workspace">
        {(
          [
            ['products', 'Products & stock'],
            ['orders', 'Orders'],
            ['notifications', 'Email delivery'],
          ] as const
        ).map(([id, label]) => (
          <button
            className={`admin-tab${tab === id ? ' admin-tab--active' : ''}`}
            aria-pressed={tab === id}
            type="button"
            key={id}
            onClick={() => setTab(id)}
          >
            {label}
          </button>
        ))}
      </nav>
      {tab === 'products' && (
        <section aria-label="Products and stock">
          <ProductWorkspace onMessage={setMessage} />
        </section>
      )}
      {tab === 'orders' && (
        <section aria-label="Orders">
          <OrderWorkspace onMessage={setMessage} />
        </section>
      )}
      {tab === 'notifications' && (
        <section aria-label="Email delivery">
          <NotificationWorkspace />
        </section>
      )}
    </main>
  );
}

function ProductWorkspace({
  onMessage,
}: {
  onMessage: (message: string) => void;
}) {
  const [page, setPage] = useState(0);
  const [query, setQuery] = useState('');
  const [search, setSearch] = useState('');
  const [products, setProducts] = useState<PageResponse<AdminProduct> | null>(
    null,
  );
  const [categories, setCategories] = useState<AdminCategory[]>([]);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [selected, setSelected] = useState<AdminProduct | 'new' | null>(null);
  const [reload, setReload] = useState(0);

  useEffect(() => {
    getAdminCategories()
      .then(setCategories)
      .catch(() => setCategories([]));
  }, []);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    getAdminProducts(page, search)
      .then((result) => {
        if (active) setProducts(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setError(
            reason instanceof Error
              ? reason.message
              : 'Products could not be loaded.',
          );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [page, search, reload]);

  async function saveProduct(data: ProductUpsert, id?: string) {
    const saved = await saveAdminProduct(data, id);
    setSelected(saved);
    setReload((count) => count + 1);
    onMessage(
      id
        ? 'Product details saved.'
        : 'Product created. You can now set stock and add images.',
    );
    return saved;
  }

  async function archiveProduct(id: string) {
    if (
      !window.confirm(
        'Archive this product? It will no longer appear in the customer catalog.',
      )
    )
      return;
    await archiveAdminProduct(id);
    setSelected(null);
    setReload((count) => count + 1);
    onMessage('Product archived.');
  }

  return (
    <div className="admin-workspace">
      <section className="admin-list-panel surface-card">
        <div className="surface-card__heading surface-card__heading--row">
          <div>
            <span className="section-kicker">Catalog</span>
            <h2>
              Products{' '}
              <span className="heading-count">
                {products?.totalElements ?? '—'}
              </span>
            </h2>
          </div>
          <button
            className="button button--primary button--small"
            type="button"
            onClick={() => setSelected('new')}
          >
            + Add product
          </button>
        </div>
        <form
          className="admin-search"
          onSubmit={(event) => {
            event.preventDefault();
            setPage(0);
            setSearch(query.trim());
          }}
        >
          <label className="sr-only" htmlFor="admin-product-search">
            Search products
          </label>
          <input
            id="admin-product-search"
            type="search"
            value={query}
            onChange={(event) => setQuery(event.target.value)}
            placeholder="Search by name or SKU"
          />
          <button className="button button--quiet" type="submit">
            Search
          </button>
        </form>
        {loading ? (
          <LoadingState label="Loading catalog…" />
        ) : error ? (
          <ErrorNotice
            message={error}
            onRetry={() => setReload((count) => count + 1)}
          />
        ) : !products?.content.length ? (
          <p className="panel-message">
            No products found. Add one to start building the catalog.
          </p>
        ) : (
          <div className="admin-product-list">
            {products.content.map((product) => (
              <button
                className={`admin-product-row${typeof selected === 'object' && selected?.id === product.id ? ' admin-product-row--selected' : ''}`}
                type="button"
                key={product.id}
                onClick={() => setSelected(product)}
              >
                <span className="admin-product-thumb" aria-hidden="true">
                  {product.images[0] ? (
                    <img src={product.images[0].url} alt="" />
                  ) : (
                    product.name.slice(0, 1).toUpperCase()
                  )}
                </span>
                <span className="admin-product-row__copy">
                  <strong>{product.name}</strong>
                  <small>
                    {product.sku} · {product.slug}
                  </small>
                </span>
                <span className="admin-product-row__end">
                  <StatusBadge status={product.status} />
                  <strong>
                    {formatPrice(product.price, product.currency)}
                  </strong>
                </span>
              </button>
            ))}
          </div>
        )}
        {products && products.totalPages > 1 && (
          <nav
            className="pagination pagination--compact"
            aria-label="Admin product pages"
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
              {page + 1} / {products.totalPages}
            </span>
            <button
              className="button button--quiet"
              type="button"
              disabled={!products.hasNext}
              onClick={() => setPage((value) => value + 1)}
            >
              Next
            </button>
          </nav>
        )}
      </section>
      <section className="admin-editor-panel" aria-label="Product editor">
        {selected ? (
          <ProductEditor
            key={typeof selected === 'object' ? selected.id : 'new-product'}
            product={selected}
            categories={categories.filter((category) => category.active)}
            onSave={saveProduct}
            onArchive={archiveProduct}
            onMessage={onMessage}
          />
        ) : (
          <EmptyState
            title="Choose a product"
            description="Select an item to edit its details and stock, or create a new product."
          />
        )}
      </section>
    </div>
  );
}

function ProductEditor({
  product,
  categories,
  onSave,
  onArchive,
  onMessage,
}: {
  product: AdminProduct | 'new';
  categories: AdminCategory[];
  onSave: (data: ProductUpsert, id?: string) => Promise<AdminProduct>;
  onArchive: (id: string) => Promise<void>;
  onMessage: (message: string) => void;
}) {
  const existing = product !== 'new';
  const [sku, setSku] = useState(existing ? product.sku : '');
  const [slug, setSlug] = useState(existing ? product.slug : '');
  const [name, setName] = useState(existing ? product.name : '');
  const [description, setDescription] = useState(
    existing ? (product.description ?? '') : '',
  );
  const [brand, setBrand] = useState(existing ? (product.brand ?? '') : '');
  const [price, setPrice] = useState(existing ? String(product.price) : '');
  const [currency, setCurrency] = useState(existing ? product.currency : 'INR');
  const [status, setStatus] = useState<AdminProduct['status']>(
    existing ? product.status : 'DRAFT',
  );
  const [categoryId, setCategoryId] = useState(
    existing ? (product.categoryId ?? '') : '',
  );
  const [attributes, setAttributes] = useState<ProductAttribute[]>(
    existing ? product.attributes : [],
  );
  const [images, setImages] = useState<ProductImage[]>(
    existing ? product.images : [],
  );
  const [inventory, setInventory] = useState<Inventory | null>(null);
  const [stockValue, setStockValue] = useState('0');
  const [imageFile, setImageFile] = useState<File | null>(null);
  const [altText, setAltText] = useState('');
  const [busy, setBusy] = useState(false);
  const [stockBusy, setStockBusy] = useState(false);
  const [error, setError] = useState('');

  useEffect(() => {
    if (!existing) return;
    let active = true;
    getInventory(product.id)
      .then((result) => {
        if (!active) return;
        setInventory(result);
        setStockValue(String(result.quantityOnHand));
      })
      .catch((reason: unknown) => {
        if (active)
          setError(
            reason instanceof Error
              ? reason.message
              : 'Inventory could not be loaded.',
          );
      });
    return () => {
      active = false;
    };
  }, [existing, product]);

  async function save(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setBusy(true);
    setError('');
    try {
      await onSave(
        {
          sku: sku.trim(),
          slug: slug.trim(),
          name: name.trim(),
          description,
          brand,
          price: Number(price),
          currency: currency.toUpperCase(),
          status,
          categoryId: categoryId || null,
          attributes: attributes.filter(
            (attribute) => attribute.name.trim() && attribute.value.trim(),
          ),
        },
        existing ? product.id : undefined,
      );
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'Product could not be saved.',
      );
    } finally {
      setBusy(false);
    }
  }

  async function saveStock() {
    if (!existing) return;
    setStockBusy(true);
    setError('');
    try {
      const updated = await updateInventory(product.id, Number(stockValue));
      setInventory(updated);
      onMessage('Inventory updated.');
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'Inventory could not be updated.',
      );
    } finally {
      setStockBusy(false);
    }
  }

  async function uploadImage(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    if (!existing || !imageFile) return;
    const form = event.currentTarget;
    setBusy(true);
    setError('');
    try {
      const image = await uploadProductImage(
        product.id,
        imageFile,
        altText.trim(),
        images.length,
      );
      setImages((current) => [...current, image]);
      setImageFile(null);
      setAltText('');
      form.reset();
      onMessage('Product image uploaded.');
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'Image could not be uploaded.',
      );
    } finally {
      setBusy(false);
    }
  }

  async function removeImage(imageId: string) {
    if (!existing || !window.confirm('Remove this product image?')) return;
    setError('');
    try {
      await deleteProductImage(product.id, imageId);
      setImages((current) => current.filter((image) => image.id !== imageId));
      onMessage('Product image removed.');
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'Image could not be removed.',
      );
    }
  }

  return (
    <div className="surface-card product-editor">
      <div className="surface-card__heading surface-card__heading--row">
        <div>
          <span className="section-kicker">
            {existing ? 'Product details' : 'New item'}
          </span>
          <h2>{existing ? product.name : 'Add a product'}</h2>
        </div>
        {existing && <StatusBadge status={product.status} />}
      </div>
      {error && <ErrorNotice message={error} />}
      <form className="form-stack" onSubmit={save}>
        <div className="form-grid form-grid--two">
          <label className="field">
            <span>Product name</span>
            <input
              required
              maxLength={180}
              value={name}
              onChange={(event) => setName(event.target.value)}
            />
          </label>
          <label className="field">
            <span>SKU</span>
            <input
              required
              maxLength={80}
              pattern="[A-Za-z0-9._-]+"
              value={sku}
              onChange={(event) => setSku(event.target.value)}
            />
          </label>
          <label className="field">
            <span>URL slug</span>
            <input
              required
              maxLength={160}
              pattern="[A-Za-z0-9]+(?:-[A-Za-z0-9]+)*"
              value={slug}
              onChange={(event) => setSlug(event.target.value)}
            />
          </label>
          <label className="field">
            <span>
              Brand <small>Optional</small>
            </span>
            <input
              maxLength={120}
              value={brand}
              onChange={(event) => setBrand(event.target.value)}
            />
          </label>
          <label className="field">
            <span>Price</span>
            <input
              type="number"
              min="0"
              step="0.01"
              required
              value={price}
              onChange={(event) => setPrice(event.target.value)}
            />
          </label>
          <label className="field">
            <span>Currency</span>
            <input
              required
              minLength={3}
              maxLength={3}
              pattern="[A-Za-z]{3}"
              value={currency}
              onChange={(event) =>
                setCurrency(event.target.value.toUpperCase())
              }
            />
          </label>
          <label className="field">
            <span>Category</span>
            <select
              value={categoryId}
              onChange={(event) => setCategoryId(event.target.value)}
            >
              <option value="">No category</option>
              {categories.map((category) => (
                <option key={category.id} value={category.id}>
                  {category.name}
                </option>
              ))}
            </select>
          </label>
          <label className="field">
            <span>Visibility</span>
            <select
              value={status}
              onChange={(event) =>
                setStatus(event.target.value as AdminProduct['status'])
              }
            >
              <option value="DRAFT">Draft</option>
              <option value="ACTIVE">Active</option>
              <option value="ARCHIVED">Archived</option>
            </select>
          </label>
        </div>
        <label className="field">
          <span>
            Description <small>Optional</small>
          </span>
          <textarea
            maxLength={6000}
            rows={4}
            value={description}
            onChange={(event) => setDescription(event.target.value)}
          />
        </label>
        <div className="attribute-editor">
          <div className="attribute-editor__heading">
            <div>
              <span className="section-kicker">Details</span>
              <h3>Product attributes</h3>
            </div>
            <button
              className="button button--quiet button--small"
              type="button"
              onClick={() =>
                setAttributes((items) => [...items, { name: '', value: '' }])
              }
            >
              + Add detail
            </button>
          </div>
          {attributes.length === 0 && (
            <p className="panel-message">
              Add useful details such as color, size, or material.
            </p>
          )}
          {attributes.map((attribute, index) => (
            <div className="attribute-row" key={`${index}-${attribute.name}`}>
              <label className="field">
                <span>Label</span>
                <input
                  maxLength={80}
                  value={attribute.name}
                  onChange={(event) =>
                    setAttributes((items) =>
                      items.map((item, i) =>
                        i === index
                          ? { ...item, name: event.target.value }
                          : item,
                      ),
                    )
                  }
                />
              </label>
              <label className="field">
                <span>Value</span>
                <input
                  maxLength={240}
                  value={attribute.value}
                  onChange={(event) =>
                    setAttributes((items) =>
                      items.map((item, i) =>
                        i === index
                          ? { ...item, value: event.target.value }
                          : item,
                      ),
                    )
                  }
                />
              </label>
              <button
                className="icon-button"
                type="button"
                aria-label={`Remove detail ${index + 1}`}
                onClick={() =>
                  setAttributes((items) => items.filter((_, i) => i !== index))
                }
              >
                ×
              </button>
            </div>
          ))}
        </div>
        <div className="form-actions form-actions--split">
          {existing && (
            <button
              className="button button--danger-quiet"
              type="button"
              onClick={() => void onArchive(product.id)}
            >
              Archive product
            </button>
          )}
          <button
            className="button button--primary"
            type="submit"
            disabled={busy}
          >
            {busy ? 'Saving…' : existing ? 'Save product' : 'Create product'}
          </button>
        </div>
      </form>

      {existing && (
        <>
          <section className="editor-section">
            <div className="attribute-editor__heading">
              <div>
                <span className="section-kicker">Availability</span>
                <h3>Stock on hand</h3>
              </div>
              {inventory && (
                <span className="stock-count">
                  {inventory.availableQuantity} available
                </span>
              )}
            </div>
            {inventory && (
              <p className="panel-message">
                {inventory.quantityReserved} units reserved for active
                checkouts.
              </p>
            )}
            <div className="stock-editor-row">
              <label className="field">
                <span>Quantity on hand</span>
                <input
                  type="number"
                  min={0}
                  step={1}
                  value={stockValue}
                  onChange={(event) => setStockValue(event.target.value)}
                />
              </label>
              <button
                className="button button--secondary"
                type="button"
                disabled={stockBusy || !inventory}
                onClick={() => void saveStock()}
              >
                {stockBusy ? 'Saving…' : 'Update stock'}
              </button>
            </div>
          </section>
          <section className="editor-section">
            <div className="attribute-editor__heading">
              <div>
                <span className="section-kicker">Photography</span>
                <h3>Product images</h3>
              </div>
            </div>
            {images.length > 0 && (
              <div className="admin-image-grid">
                {images.map((image) => (
                  <div className="admin-image" key={image.id}>
                    <img src={image.url} alt={image.altText || product.name} />
                    <button
                      className="icon-button admin-image__remove"
                      type="button"
                      aria-label="Remove image"
                      onClick={() => void removeImage(image.id)}
                    >
                      ×
                    </button>
                  </div>
                ))}
              </div>
            )}
            <form
              className="upload-form"
              onSubmit={(event) => void uploadImage(event)}
            >
              <label className="field">
                <span>Choose an image</span>
                <input
                  type="file"
                  accept="image/jpeg,image/png,image/webp"
                  required
                  onChange={(event) =>
                    setImageFile(event.target.files?.[0] ?? null)
                  }
                />
              </label>
              <label className="field">
                <span>Alternative text</span>
                <input
                  required
                  maxLength={240}
                  value={altText}
                  onChange={(event) => setAltText(event.target.value)}
                />
              </label>
              <button
                className="button button--quiet"
                type="submit"
                disabled={busy || !imageFile}
              >
                Upload image
              </button>
            </form>
          </section>
        </>
      )}
    </div>
  );
}

function OrderWorkspace({
  onMessage,
}: {
  onMessage: (message: string) => void;
}) {
  const [page, setPage] = useState(0);
  const [status, setStatus] = useState('');
  const [orders, setOrders] = useState<PageResponse<OrderSummary> | null>(null);
  const [selectedId, setSelectedId] = useState('');
  const [detail, setDetail] = useState<OrderDetail | null>(null);
  const [loading, setLoading] = useState(true);
  const [detailLoading, setDetailLoading] = useState(false);
  const [error, setError] = useState('');
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    getAdminOrders(page, status)
      .then((result) => {
        if (active) setOrders(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setError(
            reason instanceof Error
              ? reason.message
              : 'Orders could not be loaded.',
          );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [page, status, reload]);

  useEffect(() => {
    if (!selectedId) {
      setDetail(null);
      return;
    }
    let active = true;
    setDetailLoading(true);
    getAdminOrder(selectedId)
      .then((result) => {
        if (active) setDetail(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setError(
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
  }, [selectedId, reload]);

  async function advance(statusValue: string) {
    if (!detail) return;
    setError('');
    try {
      const updated = await updateOrderStatus(detail.orderId, statusValue);
      setDetail(updated);
      setReload((value) => value + 1);
      onMessage(`Order moved to ${statusValue.toLowerCase()}.`);
    } catch (reason) {
      setError(
        reason instanceof Error
          ? reason.message
          : 'Order status could not be changed.',
      );
    }
  }

  return (
    <div className="admin-workspace admin-workspace--orders">
      <section className="admin-list-panel surface-card">
        <div className="surface-card__heading surface-card__heading--row">
          <div>
            <span className="section-kicker">Fulfillment</span>
            <h2>Orders</h2>
          </div>
          <label className="field field--compact">
            <span className="sr-only">Filter by status</span>
            <select
              value={status}
              onChange={(event) => {
                setStatus(event.target.value);
                setPage(0);
              }}
            >
              <option value="">All statuses</option>
              {[
                'CONFIRMED',
                'PROCESSING',
                'SHIPPED',
                'DELIVERED',
                'PAYMENT_FAILED',
              ].map((value) => (
                <option key={value} value={value}>
                  {value.replaceAll('_', ' ').toLowerCase()}
                </option>
              ))}
            </select>
          </label>
        </div>
        {error && (
          <ErrorNotice
            message={error}
            onRetry={() => setReload((value) => value + 1)}
          />
        )}
        {loading ? (
          <LoadingState label="Loading orders…" />
        ) : !orders?.content.length ? (
          <p className="panel-message">No orders match this view.</p>
        ) : (
          <div className="admin-order-list">
            {orders.content.map((order) => (
              <button
                className={`admin-order-row${selectedId === order.orderId ? ' admin-order-row--selected' : ''}`}
                type="button"
                key={order.orderId}
                onClick={() => setSelectedId(order.orderId)}
              >
                <span>
                  <strong>#{order.orderId.slice(0, 8).toUpperCase()}</strong>
                  <small>
                    {formatDate(order.createdAt)} · {order.itemCount} items
                  </small>
                </span>
                <span>
                  <StatusBadge status={order.orderStatus} />
                  <strong>
                    {formatPrice(order.totalAmount, order.currency)}
                  </strong>
                </span>
              </button>
            ))}
          </div>
        )}
        {orders && orders.totalPages > 1 && (
          <nav
            className="pagination pagination--compact"
            aria-label="Admin order pages"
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
              {page + 1} / {orders.totalPages}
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
        )}
      </section>
      <section
        className="admin-editor-panel surface-card"
        aria-label="Order fulfillment detail"
      >
        {detailLoading ? (
          <LoadingState label="Loading order…" />
        ) : detail ? (
          <AdminOrderDetail
            order={detail}
            onAdvance={(next) => void advance(next)}
          />
        ) : (
          <EmptyState
            title="Select an order"
            description="Review the customer’s order and update shipment status here."
          />
        )}
      </section>
    </div>
  );
}

function AdminOrderDetail({
  order,
  onAdvance,
}: {
  order: OrderDetail;
  onAdvance: (status: string) => void;
}) {
  const nextStatus: Record<string, string> = {
    CONFIRMED: 'PROCESSING',
    PROCESSING: 'SHIPPED',
    SHIPPED: 'DELIVERED',
  };
  return (
    <>
      <div className="surface-card__heading surface-card__heading--row">
        <div>
          <span className="section-kicker">Order detail</span>
          <h2>#{order.orderId.slice(0, 8).toUpperCase()}</h2>
        </div>
        <StatusBadge status={order.orderStatus} />
      </div>
      <p className="order-detail-date">
        Placed {formatDate(order.createdAt)} · Payment{' '}
        {order.paymentStatus.toLowerCase()}
      </p>
      <div className="order-detail-section">
        <h3>Customer and delivery</h3>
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
      <div className="order-detail-section">
        <h3>Items</h3>
        {order.items.map((item) => (
          <div className="order-item" key={`${item.sku}-${item.productName}`}>
            <span>
              <strong>{item.productName}</strong>
              <small>
                {item.sku} · Qty {item.quantity}
              </small>
            </span>
            <strong>{formatPrice(item.lineTotal, order.currency)}</strong>
          </div>
        ))}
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
        <div className="order-total-lines__grand">
          <span>Total</span>
          <strong>{formatPrice(order.totalAmount, order.currency)}</strong>
        </div>
      </div>
      {nextStatus[order.orderStatus] && (
        <button
          className="button button--primary button--wide"
          type="button"
          onClick={() => onAdvance(nextStatus[order.orderStatus])}
        >
          Mark {nextStatus[order.orderStatus].toLowerCase()}
        </button>
      )}
      <p className="form-footnote">
        Shipment status changes are recorded with the admin account and
        timestamp.
      </p>
    </>
  );
}

function NotificationWorkspace() {
  const [page, setPage] = useState(0);
  const [notifications, setNotifications] =
    useState<FailedNotificationPage | null>(null);
  const [loading, setLoading] = useState(true);
  const [error, setError] = useState('');
  const [reload, setReload] = useState(0);

  useEffect(() => {
    let active = true;
    setLoading(true);
    setError('');
    getFailedNotifications(page)
      .then((result) => {
        if (active) setNotifications(result);
      })
      .catch((reason: unknown) => {
        if (active)
          setError(
            reason instanceof Error
              ? reason.message
              : 'Delivery history could not be loaded.',
          );
      })
      .finally(() => {
        if (active) setLoading(false);
      });
    return () => {
      active = false;
    };
  }, [page, reload]);

  return (
    <section className="surface-card notification-workspace">
      <div className="surface-card__heading surface-card__heading--row">
        <div>
          <span className="section-kicker">Delivery health</span>
          <h2>Email delivery issues</h2>
        </div>
        <button
          className="button button--quiet button--small"
          type="button"
          onClick={() => setReload((value) => value + 1)}
        >
          Refresh
        </button>
      </div>
      <p className="panel-message">
        Failed messages are retried automatically before they appear here.
        Sensitive recipient and message details are not shown.
      </p>
      {error && (
        <ErrorNotice
          message={error}
          onRetry={() => setReload((value) => value + 1)}
        />
      )}
      {loading ? (
        <LoadingState label="Checking email delivery…" />
      ) : !notifications?.items.length ? (
        <EmptyState
          title="No failed emails."
          description="If a message reaches its retry limit, it will be listed here with a safe error type."
        />
      ) : (
        <>
          <div className="failure-list">
            {notifications.items.map((notification) => (
              <article className="failure-row" key={notification.id}>
                <span className="failure-icon" aria-hidden="true">
                  !
                </span>
                <span className="failure-row__copy">
                  <strong>
                    {notification.eventType.replaceAll('_', ' ').toLowerCase()}
                  </strong>
                  <small>
                    Created {formatDate(notification.createdAt)} ·{' '}
                    {notification.attempts} attempts · {notification.errorCode}
                  </small>
                </span>
                <span className="failure-id">
                  {notification.id.slice(0, 8).toUpperCase()}
                </span>
              </article>
            ))}
          </div>
          {notifications.totalPages > 1 && (
            <nav className="pagination" aria-label="Failed email pages">
              <button
                className="button button--quiet"
                type="button"
                disabled={page === 0}
                onClick={() => setPage((value) => Math.max(0, value - 1))}
              >
                Previous
              </button>
              <span>
                Page {page + 1} of {notifications.totalPages}
              </span>
              <button
                className="button button--quiet"
                type="button"
                disabled={page + 1 >= notifications.totalPages}
                onClick={() => setPage((value) => value + 1)}
              >
                Next
              </button>
            </nav>
          )}
        </>
      )}
    </section>
  );
}
