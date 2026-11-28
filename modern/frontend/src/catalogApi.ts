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

export type PageResponse<T> = {
  content: T[];
  page: number;
  size: number;
  totalElements: number;
  totalPages: number;
  hasNext: boolean;
};

type ProblemResponse = {
  detail?: string;
};

async function getJson<T>(url: string, signal?: AbortSignal): Promise<T> {
  const response = await fetch(url, { signal });
  if (!response.ok) {
    const problem = (await response
      .json()
      .catch(() => ({}))) as ProblemResponse;
    throw new Error(
      problem.detail ?? 'We could not load the catalog. Please try again.',
    );
  }
  return (await response.json()) as T;
}

export function getCategories(
  signal?: AbortSignal,
): Promise<CategorySummary[]> {
  return getJson('/api/catalog/categories', signal);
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
): Promise<PageResponse<ProductSummary>> {
  const params = new URLSearchParams({
    page: String(filters.page),
    size: String(filters.size),
    sort: filters.sort,
    direction: filters.sort === 'newest' ? 'desc' : 'asc',
  });
  if (filters.q) params.set('q', filters.q);
  if (filters.category) params.set('category', filters.category);
  if (filters.brand) params.set('brand', filters.brand);
  if (filters.attribute && filters.value) {
    params.set('attribute', `${filters.attribute}=${filters.value}`);
  }
  return getJson(`/api/catalog/products?${params.toString()}`, signal);
}

export function getProduct(
  slug: string,
  signal?: AbortSignal,
): Promise<ProductDetail> {
  return getJson(`/api/catalog/products/${encodeURIComponent(slug)}`, signal);
}
