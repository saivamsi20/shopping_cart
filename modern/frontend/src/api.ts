export type CategorySummary = {
  id: string;
  slug: string;
  name: string;
};

export type ProductImage = {
  id: string;
  url: string;
  altText: string;
  contentType: string;
  displayOrder: number;
};

export type ProductAttribute = {
  name: string;
  value: string;
};

export type ProductSummary = {
  id: string;
  slug: string;
  name: string;
  brand: string | null;
  price: number;
  currency: string;
  inStock: boolean;
  category: CategorySummary | null;
  images: ProductImage[];
};

export type ProductDetail = ProductSummary & {
  description: string | null;
  attributes: ProductAttribute[];
};

export type AdminProduct = {
  id: string;
  sku: string;
  slug: string;
  name: string;
  description: string | null;
  brand: string | null;
  price: number;
  currency: string;
  status: 'DRAFT' | 'ACTIVE' | 'ARCHIVED';
  categoryId: string | null;
  attributes: ProductAttribute[];
  images: ProductImage[];
};

export type AdminCategory = CategorySummary & {
  description: string | null;
  parentId: string | null;
  parentSlug: string | null;
  active: boolean;
};

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
};

export type Account = {
  id: string;
  email: string;
  fullName: string;
  roles: string[];
};

export type CartItem = {
  productId: string;
  slug: string;
  name: string;
  quantity: number;
  unitPrice: number;
  currency: string;
  lineTotal: number;
  availableQuantity: number;
  purchasable: boolean;
  stockSufficient: boolean;
};

export type Cart = {
  id: string;
  items: CartItem[];
};

export type CheckoutItem = {
  productId: string;
  productName: string;
  sku: string;
  quantity: number;
  unitPrice: number;
  lineTotal: number;
};

export type CheckoutResult = {
  orderId: string;
  orderStatus: string;
  paymentStatus: string;
  subtotal: number;
  shippingAmount: number;
  totalAmount: number;
  currency: string;
  items: CheckoutItem[];
  createdAt: string;
  checkoutUrl: string | null;
};

export type OrderSummary = {
  orderId: string;
  orderStatus: string;
  paymentStatus: string;
  totalAmount: number;
  currency: string;
  itemCount: number;
  createdAt: string;
  updatedAt: string;
};

export type OrderDetail = OrderSummary & {
  subtotal: number;
  shippingAmount: number;
  shippingAddress: {
    recipient: string;
    addressLine1: string;
    addressLine2: string | null;
    city: string;
    region: string;
    postalCode: string;
    countryCode: string;
  };
  items: CheckoutItem[];
  statusHistory: {
    fromStatus: string | null;
    toStatus: string;
    changeSource: string;
    changedAt: string;
  }[];
};

export type Inventory = {
  quantityOnHand: number;
  quantityReserved: number;
  availableQuantity: number;
  updatedAt: string;
};

export type BackInStockRequest = {
  requestId: string;
  productId: string;
  status: 'ACTIVE' | 'NOTIFIED' | 'CANCELLED';
  createdAt: string;
};

export type FailedNotification = {
  id: string;
  eventType: string;
  attempts: number;
  errorCode: string;
  createdAt: string;
};

export type FailedNotificationPage = {
  items: FailedNotification[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
};

export type ProductUpsert = {
  sku: string;
  slug: string;
  name: string;
  description: string;
  brand: string;
  price: number;
  currency: string;
  status: AdminProduct['status'];
  categoryId: string | null;
  attributes: ProductAttribute[];
};

type ProblemResponse = {
  detail?: string;
  title?: string;
};

export class ApiError extends Error {
  readonly status: number;

  constructor(message: string, status: number) {
    super(message);
    this.name = 'ApiError';
    this.status = status;
  }
}

type RequestOptions = Omit<RequestInit, 'body' | 'headers'> & {
  body?: BodyInit | null;
  headers?: HeadersInit;
};

type CsrfToken = {
  token: string;
  headerName: string;
};

let cachedCsrfToken: CsrfToken | null = null;

async function loadCsrfToken(signal?: AbortSignal): Promise<CsrfToken> {
  if (cachedCsrfToken) return cachedCsrfToken;
  const response = await fetch('/api/auth/csrf', {
    credentials: 'same-origin',
    signal,
    headers: { Accept: 'application/json' },
  });
  if (!response.ok) {
    throw new ApiError(
      'We could not prepare a secure request. Try again.',
      response.status,
    );
  }
  cachedCsrfToken = (await response.json()) as CsrfToken;
  return cachedCsrfToken;
}

export function clearCsrfToken() {
  cachedCsrfToken = null;
}

export async function apiRequest<T>(
  path: string,
  options: RequestOptions = {},
): Promise<T> {
  const method = (options.method ?? 'GET').toUpperCase();
  const headers = new Headers(options.headers);
  headers.set('Accept', 'application/json');
  const hasJsonBody =
    options.body !== undefined &&
    options.body !== null &&
    !(options.body instanceof FormData);
  if (hasJsonBody && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json');
  }
  if (!['GET', 'HEAD', 'OPTIONS'].includes(method)) {
    const csrf = await loadCsrfToken(options.signal ?? undefined);
    headers.set(csrf.headerName, csrf.token);
  }

  const response = await fetch(path, {
    ...options,
    method,
    headers,
    credentials: 'same-origin',
  });
  if (!response.ok) {
    const problem = (await response
      .json()
      .catch(() => ({}))) as ProblemResponse;
    const fallback =
      response.status === 401
        ? 'Please sign in to continue.'
        : response.status === 403
          ? 'You do not have permission to do that.'
          : 'The request could not be completed. Please try again.';
    throw new ApiError(
      problem.detail ?? problem.title ?? fallback,
      response.status,
    );
  }
  if (response.status === 204) return undefined as T;
  return (await response.json()) as T;
}

function toQuery(values: Record<string, string | number | undefined>) {
  const params = new URLSearchParams();
  for (const [key, value] of Object.entries(values)) {
    if (value !== undefined && value !== '') params.set(key, String(value));
  }
  return params.toString();
}

export function getCategories(signal?: AbortSignal) {
  return apiRequest<CategorySummary[]>('/api/catalog/categories', { signal });
}

export function getProducts(
  filters: {
    q: string;
    category: string;
    brand: string;
    attribute: string;
    value: string;
    sort: string;
    page: number;
    size: number;
  },
  signal?: AbortSignal,
) {
  const params = new URLSearchParams(
    toQuery({
      page: filters.page,
      size: filters.size,
      sort: filters.sort,
      direction: filters.sort === 'newest' ? 'desc' : 'asc',
      q: filters.q,
      category: filters.category,
      brand: filters.brand,
      attribute:
        filters.attribute && filters.value
          ? `${filters.attribute}=${filters.value}`
          : undefined,
    }),
  );
  return apiRequest<PageResponse<ProductSummary>>(
    `/api/catalog/products?${params.toString()}`,
    { signal },
  );
}

export function getProduct(slug: string, signal?: AbortSignal) {
  return apiRequest<ProductDetail>(
    `/api/catalog/products/${encodeURIComponent(slug)}`,
    { signal },
  );
}

export async function getCurrentAccount(): Promise<Account | null> {
  try {
    return await apiRequest<Account>('/api/users/me');
  } catch (error) {
    if (error instanceof ApiError && error.status === 401) return null;
    throw error;
  }
}

export async function login(email: string, password: string) {
  clearCsrfToken();
  const result = await apiRequest<{ account: Account }>('/api/auth/login', {
    method: 'POST',
    body: JSON.stringify({ email, password }),
  });
  clearCsrfToken();
  return result.account;
}

export function registerAccount(
  email: string,
  password: string,
  fullName: string,
) {
  return apiRequest<Account>('/api/auth/register', {
    method: 'POST',
    body: JSON.stringify({ email, password, fullName }),
  });
}

export async function logout() {
  await apiRequest<void>('/api/auth/logout', { method: 'POST' });
  clearCsrfToken();
}

export function updateAccount(email: string, fullName: string) {
  return apiRequest<Account>('/api/users/me', {
    method: 'PATCH',
    body: JSON.stringify({ email, fullName }),
  });
}

export function getCart() {
  return apiRequest<Cart>('/api/cart');
}

export function addCartItem(productId: string, quantity: number) {
  return apiRequest<Cart>('/api/cart/items', {
    method: 'POST',
    body: JSON.stringify({ productId, quantity }),
  });
}

export function updateCartItem(productId: string, quantity: number) {
  return apiRequest<Cart>(`/api/cart/items/${productId}`, {
    method: 'PUT',
    body: JSON.stringify({ quantity }),
  });
}

export function removeCartItem(productId: string) {
  return apiRequest<void>(`/api/cart/items/${productId}`, { method: 'DELETE' });
}

export function checkout(
  idempotencyKey: string,
  shippingAddress: {
    recipient: string;
    addressLine1: string;
    addressLine2: string;
    city: string;
    region: string;
    postalCode: string;
    countryCode: string;
  },
) {
  return apiRequest<CheckoutResult>('/api/checkout', {
    method: 'POST',
    headers: { 'Idempotency-Key': idempotencyKey },
    body: JSON.stringify({ shippingAddress }),
  });
}

export function getOrders(page = 0) {
  return apiRequest<PageResponse<OrderSummary>>(
    `/api/orders?page=${page}&size=10`,
  );
}

export function getOrder(orderId: string) {
  return apiRequest<OrderDetail>(`/api/orders/${orderId}`);
}

export function getAdminOrder(orderId: string) {
  return apiRequest<OrderDetail>(`/api/admin/orders/${orderId}`);
}

export function createBackInStockRequest(productId: string) {
  return apiRequest<BackInStockRequest>('/api/back-in-stock-requests', {
    method: 'POST',
    body: JSON.stringify({ productId }),
  });
}

export function getAdminProducts(page = 0, q = '') {
  return apiRequest<PageResponse<AdminProduct>>(
    `/api/admin/products?${toQuery({ page, size: 12, q, sort: 'name', direction: 'asc' })}`,
  );
}

export function getAdminCategories() {
  return apiRequest<AdminCategory[]>('/api/admin/categories');
}

export function saveAdminProduct(product: ProductUpsert, productId?: string) {
  return apiRequest<AdminProduct>(
    productId ? `/api/admin/products/${productId}` : '/api/admin/products',
    {
      method: productId ? 'PUT' : 'POST',
      body: JSON.stringify(product),
    },
  );
}

export function archiveAdminProduct(productId: string) {
  return apiRequest<void>(`/api/admin/products/${productId}/archive`, {
    method: 'POST',
  });
}

export function uploadProductImage(
  productId: string,
  file: File,
  altText: string,
  displayOrder: number,
) {
  const form = new FormData();
  form.append('file', file);
  return apiRequest<ProductImage>(
    `/api/admin/products/${productId}/images?${toQuery({ altText, displayOrder })}`,
    { method: 'POST', body: form },
  );
}

export function deleteProductImage(productId: string, imageId: string) {
  return apiRequest<void>(
    `/api/admin/products/${productId}/images/${imageId}`,
    { method: 'DELETE' },
  );
}

export function getInventory(productId: string) {
  return apiRequest<Inventory>(`/api/admin/products/${productId}/inventory`);
}

export function updateInventory(productId: string, quantityOnHand: number) {
  return apiRequest<Inventory>(`/api/admin/products/${productId}/inventory`, {
    method: 'PUT',
    body: JSON.stringify({ quantityOnHand }),
  });
}

export function getAdminOrders(page = 0, status = '') {
  return apiRequest<PageResponse<OrderSummary>>(
    `/api/admin/orders?${toQuery({ page, size: 12, status })}`,
  );
}

export function updateOrderStatus(orderId: string, status: string) {
  return apiRequest<OrderDetail>(`/api/admin/orders/${orderId}/status`, {
    method: 'PUT',
    body: JSON.stringify({ status }),
  });
}

export function getFailedNotifications(page = 0) {
  return apiRequest<FailedNotificationPage>(
    `/api/admin/notifications/failed?${toQuery({ page, size: 12 })}`,
  );
}
