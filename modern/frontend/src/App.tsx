import { useEffect, useState, type FormEvent } from 'react';
import {
  getCategories,
  getProduct,
  getProducts,
  type CategorySummary,
  type PageResponse,
  type ProductDetail,
  type ProductImage as ProductImageData,
  type ProductSummary,
} from './catalogApi';

const PAGE_SIZE = 12;

type SearchFilters = {
  q: string;
  brand: string;
  attribute: string;
  value: string;
};

function readProductSlug(): string | null {
  const match = window.location.hash.match(/^#\/products\/(.+)$/);
  if (!match) return null;
  try {
    return decodeURIComponent(match[1]);
  } catch {
    return null;
  }
}

function formatPrice(price: number, currency: string): string {
  return new Intl.NumberFormat(undefined, {
    style: 'currency',
    currency,
  }).format(price);
}

function ProductArtwork({
  image,
  name,
  category,
}: {
  image?: ProductImageData;
  name: string;
  category: string;
}) {
  const [imageFailed, setImageFailed] = useState(false);

  if (!image || imageFailed) {
    return (
      <div
        className="product-artwork__placeholder"
        role="img"
        aria-label={`${name} image placeholder`}
      >
        <span>{category}</span>
        <strong>{name}</strong>
      </div>
    );
  }

  return (
    <img
      className="product-artwork__image"
      src={image.url}
      alt={image.altText || name}
      loading="lazy"
      onError={() => setImageFailed(true)}
    />
  );
}

function ProductCard({
  product,
  onOpen,
}: {
  product: ProductSummary;
  onOpen: () => void;
}) {
  return (
    <button className="product-card" type="button" onClick={onOpen}>
      <span className="product-card__artwork">
        <ProductArtwork
          image={product.images[0]}
          name={product.name}
          category={product.category?.name ?? 'Featured'}
        />
      </span>
      <span className="product-card__meta">
        <span className="product-card__category">
          {product.category?.name ?? 'Shop'}
        </span>
        <span className="product-card__name">{product.name}</span>
        <span className="product-card__brand">
          {product.brand ?? 'Selected for you'}
        </span>
        <span className="product-card__price">
          {formatPrice(product.price, product.currency)}
        </span>
        <span
          className={`stock-status${product.inStock ? '' : ' stock-status--empty'}`}
        >
          {product.inStock ? 'In stock' : 'Out of stock'}
        </span>
      </span>
      <span className="product-card__action" aria-hidden="true">
        View details <span>↗</span>
      </span>
    </button>
  );
}

function ProductDetails({
  product,
  onBack,
}: {
  product: ProductDetail;
  onBack: () => void;
}) {
  return (
    <main className="detail-shell">
      <button className="back-link" type="button" onClick={onBack}>
        <span aria-hidden="true">←</span> Back to products
      </button>
      <article className="product-detail">
        <div className="product-detail__gallery">
          {product.images.length > 0 ? (
            product.images.map((image) => (
              <div className="product-detail__image" key={image.id}>
                <ProductArtwork
                  image={image}
                  name={product.name}
                  category={product.category?.name ?? 'Featured'}
                />
              </div>
            ))
          ) : (
            <div className="product-detail__image">
              <ProductArtwork
                name={product.name}
                category={product.category?.name ?? 'Featured'}
              />
            </div>
          )}
        </div>
        <div className="product-detail__copy">
          <p className="eyebrow">{product.category?.name ?? 'Shopping Cart'}</p>
          <h1>{product.name}</h1>
          {product.brand && (
            <p className="product-detail__brand">{product.brand}</p>
          )}
          <p className="product-detail__price">
            {formatPrice(product.price, product.currency)}
          </p>
          <p
            className={`stock-status${product.inStock ? '' : ' stock-status--empty'}`}
          >
            {product.inStock ? 'In stock' : 'Out of stock'}
          </p>
          <p className="product-detail__description">
            {product.description ||
              'A thoughtfully selected item for everyday use.'}
          </p>
          {product.attributes.length > 0 && (
            <dl className="product-attributes">
              {product.attributes.map((attribute) => (
                <div key={attribute.name}>
                  <dt>{attribute.name}</dt>
                  <dd>{attribute.value}</dd>
                </div>
              ))}
            </dl>
          )}
        </div>
      </article>
    </main>
  );
}

function App() {
  const [categories, setCategories] = useState<CategorySummary[]>([]);
  const [category, setCategory] = useState('');
  const [searchText, setSearchText] = useState('');
  const [brandText, setBrandText] = useState('');
  const [attributeText, setAttributeText] = useState('color');
  const [valueText, setValueText] = useState('');
  const [filters, setFilters] = useState<SearchFilters>({
    q: '',
    brand: '',
    attribute: 'color',
    value: '',
  });
  const [sort, setSort] = useState('name');
  const [pageNumber, setPageNumber] = useState(0);
  const [productsPage, setProductsPage] =
    useState<PageResponse<ProductSummary> | null>(null);
  const [listLoading, setListLoading] = useState(true);
  const [listError, setListError] = useState('');
  const [detail, setDetail] = useState<ProductDetail | null>(null);
  const [detailLoading, setDetailLoading] = useState(false);
  const [detailError, setDetailError] = useState('');
  const [selectedSlug, setSelectedSlug] = useState(readProductSlug);
  const [reloadCount, setReloadCount] = useState(0);

  useEffect(() => {
    const controller = new AbortController();
    getCategories(controller.signal)
      .then(setCategories)
      .catch((error: unknown) => {
        if (!(error instanceof DOMException && error.name === 'AbortError')) {
          setListError(
            error instanceof Error
              ? error.message
              : 'Categories are unavailable.',
          );
        }
      });
    return () => controller.abort();
  }, []);

  useEffect(() => {
    const onHashChange = () => setSelectedSlug(readProductSlug());
    window.addEventListener('hashchange', onHashChange);
    return () => window.removeEventListener('hashchange', onHashChange);
  }, []);

  useEffect(() => {
    if (!selectedSlug) {
      setDetail(null);
      setDetailError('');
      return;
    }
    const controller = new AbortController();
    setDetailLoading(true);
    setDetailError('');
    getProduct(selectedSlug, controller.signal)
      .then(setDetail)
      .catch((error: unknown) => {
        if (!(error instanceof DOMException && error.name === 'AbortError')) {
          setDetailError(
            error instanceof Error
              ? error.message
              : 'This product is unavailable.',
          );
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setDetailLoading(false);
      });
    return () => controller.abort();
  }, [selectedSlug]);

  useEffect(() => {
    if (selectedSlug) return;
    const controller = new AbortController();
    setListLoading(true);
    setListError('');
    getProducts(
      {
        ...filters,
        category,
        sort,
        page: pageNumber,
        size: PAGE_SIZE,
      },
      controller.signal,
    )
      .then(setProductsPage)
      .catch((error: unknown) => {
        if (!(error instanceof DOMException && error.name === 'AbortError')) {
          setListError(
            error instanceof Error
              ? error.message
              : 'Products are unavailable.',
          );
        }
      })
      .finally(() => {
        if (!controller.signal.aborted) setListLoading(false);
      });
    return () => controller.abort();
  }, [filters, category, sort, pageNumber, reloadCount, selectedSlug]);

  function submitSearch(event: FormEvent<HTMLFormElement>) {
    event.preventDefault();
    setPageNumber(0);
    setFilters({
      q: searchText.trim(),
      brand: brandText.trim(),
      attribute: attributeText.trim(),
      value: valueText.trim(),
    });
  }

  function showCatalog() {
    if (window.location.hash === '' || window.location.hash === '#/') {
      setSelectedSlug(null);
      return;
    }
    window.location.hash = '#/';
  }

  function openProduct(slug: string) {
    window.location.hash = `#/products/${encodeURIComponent(slug)}`;
  }

  if (selectedSlug) {
    return (
      <>
        <header className="site-header">
          <a className="brand-mark" href="#/" onClick={showCatalog}>
            <span className="brand-mark__icon" aria-hidden="true">
              S
            </span>
            <span>Studio Market</span>
          </a>
          <span className="header-caption">
            Thoughtful finds for daily life
          </span>
        </header>
        {detailLoading && (
          <p className="center-message" role="status">
            Loading product…
          </p>
        )}
        {detailError && (
          <main className="detail-shell">
            <button className="back-link" type="button" onClick={showCatalog}>
              ← Back to products
            </button>
            <p className="error-panel" role="alert">
              {detailError}
            </p>
          </main>
        )}
        {detail && <ProductDetails product={detail} onBack={showCatalog} />}
      </>
    );
  }

  return (
    <>
      <header className="site-header">
        <a className="brand-mark" href="#/" onClick={showCatalog}>
          <span className="brand-mark__icon" aria-hidden="true">
            S
          </span>
          <span>Studio Market</span>
        </a>
        <span className="header-caption">Thoughtful finds for daily life</span>
      </header>
      <main className="catalog-shell">
        <section className="catalog-hero" aria-labelledby="catalog-title">
          <div>
            <p className="eyebrow">A little something useful</p>
            <h1 id="catalog-title">Find your next favorite.</h1>
            <p>Explore the collection, then open an item to see the details.</p>
          </div>
          <div className="hero-stamp" aria-hidden="true">
            <span>Curated</span>
            <strong>
              for
              <br />
              everyday
            </strong>
          </div>
        </section>

        <form className="catalog-filters" onSubmit={submitSearch}>
          <label className="search-field">
            <span>Search products</span>
            <input
              type="search"
              value={searchText}
              onChange={(event) => setSearchText(event.target.value)}
              placeholder="Try headphones or lamp"
            />
          </label>
          <label>
            <span>Category</span>
            <select
              value={category}
              onChange={(event) => {
                setCategory(event.target.value);
                setPageNumber(0);
              }}
            >
              <option value="">All categories</option>
              {categories.map((item) => (
                <option key={item.id} value={item.slug}>
                  {item.name}
                </option>
              ))}
            </select>
          </label>
          <label>
            <span>Brand</span>
            <input
              value={brandText}
              onChange={(event) => setBrandText(event.target.value)}
              placeholder="Any brand"
            />
          </label>
          <label className="attribute-field">
            <span>Attribute</span>
            <input
              value={attributeText}
              onChange={(event) => setAttributeText(event.target.value)}
              placeholder="color"
            />
          </label>
          <label>
            <span>Value</span>
            <input
              value={valueText}
              onChange={(event) => setValueText(event.target.value)}
              placeholder="Any value"
            />
          </label>
          <button className="search-button" type="submit">
            Search
          </button>
        </form>

        <section className="catalog-results" aria-labelledby="results-heading">
          <div className="results-heading">
            <div>
              <p className="eyebrow">The collection</p>
              <h2 id="results-heading">
                {productsPage
                  ? `${productsPage.totalElements} items`
                  : 'Products'}
              </h2>
            </div>
            <label className="sort-field">
              <span>Sort by</span>
              <select
                value={sort}
                onChange={(event) => {
                  setSort(event.target.value);
                  setPageNumber(0);
                }}
              >
                <option value="name">Name</option>
                <option value="price">Price: low to high</option>
                <option value="newest">Newest</option>
              </select>
            </label>
          </div>

          {listLoading && (
            <p className="center-message" role="status">
              Loading products…
            </p>
          )}
          {listError && (
            <div className="error-panel" role="alert">
              <span>{listError}</span>
              <button
                type="button"
                onClick={() => setReloadCount((count) => count + 1)}
              >
                Try again
              </button>
            </div>
          )}
          {!listLoading && !listError && productsPage?.content.length === 0 && (
            <div className="empty-state">
              <span aria-hidden="true">⌕</span>
              <h3>No products match those filters.</h3>
              <p>Try another search, category, or attribute value.</p>
            </div>
          )}
          {!listLoading &&
            !listError &&
            productsPage &&
            productsPage.content.length > 0 && (
              <>
                <div className="product-grid">
                  {productsPage.content.map((product) => (
                    <ProductCard
                      key={product.id}
                      product={product}
                      onOpen={() => openProduct(product.slug)}
                    />
                  ))}
                </div>
                <nav className="pagination" aria-label="Product pages">
                  <button
                    type="button"
                    disabled={pageNumber === 0}
                    onClick={() =>
                      setPageNumber((page) => Math.max(0, page - 1))
                    }
                  >
                    Previous
                  </button>
                  <span>
                    Page {pageNumber + 1} of{' '}
                    {Math.max(productsPage.totalPages, 1)}
                  </span>
                  <button
                    type="button"
                    disabled={!productsPage.hasNext}
                    onClick={() => setPageNumber((page) => page + 1)}
                  >
                    Next
                  </button>
                </nav>
              </>
            )}
        </section>
      </main>
      <footer className="site-footer">
        <span>Studio Market</span>
        <span>Thoughtful finds for everyday life</span>
      </footer>
    </>
  );
}

export default App;
