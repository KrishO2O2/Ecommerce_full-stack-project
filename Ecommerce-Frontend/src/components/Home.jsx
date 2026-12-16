import { useContext, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import AppContext from "../Context/Context";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";

const CATEGORIES = [
  "",
  "Laptop",
  "Headphone",
  "Mobile",
  "Electronics",
  "Toys",
  "Fashion",
];

const Home = ({ selectedCategory, onSelectCategory }) => {
  const { data, pageInfo, isError, cartError, clearCartError, addToCart, refreshData } =
    useContext(AppContext);
  const [sortOption, setSortOption] = useState("id:asc");
  const [inStockOnly, setInStockOnly] = useState(false);
  const [recentlyAddedId, setRecentlyAddedId] = useState(null);

  const filterKey = `${selectedCategory}|${sortOption}|${inStockOnly}`;
  const [pageState, setPageState] = useState({ filterKey, page: 0 });
  const currentPage = pageState.filterKey === filterKey ? pageState.page : 0;

  useEffect(() => {
    const [sortBy, sortDir] = sortOption.split(":");
    refreshData({
      category: selectedCategory || undefined,
      available: inStockOnly ? true : undefined,
      page: currentPage,
      size: 12,
      sortBy,
      sortDir,
    });
  }, [refreshData, selectedCategory, inStockOnly, currentPage, sortOption]);

  const handleAddToCart = async (e, product) => {
    e.preventDefault();
    e.stopPropagation();
    const added = await addToCart(product);
    if (added) {
      setRecentlyAddedId(product.id);
      setTimeout(() => {
        setRecentlyAddedId((prev) => (prev === product.id ? null : prev));
      }, 900);
    }
  };

  if (isError) {
    return (
      <div className="container py-5">
        <div className="surface-card empty-state mx-auto" style={{ maxWidth: "520px" }}>
          <img
            src={unplugged}
            alt="Backend connection error"
            style={{ width: "84px", height: "84px" }}
            className="mb-3"
          />
          <h2 className="h5 mb-2">Unable to load products</h2>
          <p className="text-body-secondary mb-3">{isError}</p>
          <button
            type="button"
            className="btn btn-primary btn-sm"
            onClick={() => refreshData({ page: 0, size: 12 })}
          >
            Try again
          </button>
        </div>
      </div>
    );
  }

  return (
    <div className="container py-4">
      {cartError && (
        <div className="alert alert-warning d-flex justify-content-between align-items-center mb-3" role="alert">
          <span>{cartError}</span>
          <button
            type="button"
            className="btn-close btn-sm"
            aria-label="Dismiss cart alert"
            onClick={clearCartError}
          ></button>
        </div>
      )}
      <div className="catalog-toolbar">
        <div className="d-flex flex-wrap justify-content-between align-items-end gap-3">
          <div>
            <h1 className="h3 fw-bold mb-1">
              {selectedCategory ? `${selectedCategory} Catalog` : "Featured Products"}
            </h1>
            <p className="text-body-secondary mb-0 small">
              Showing {data.length} of {pageInfo.totalElements} curated items
            </p>
          </div>

          <div className="d-flex align-items-center gap-3 flex-wrap">
            <div className="form-check form-switch mb-0">
              <input
                className="form-check-input"
                type="checkbox"
                id="inStockSwitch"
                checked={inStockOnly}
                onChange={(e) => setInStockOnly(e.target.checked)}
              />
              <label className="form-check-label small" htmlFor="inStockSwitch">
                In stock only
              </label>
            </div>

            <div className="d-flex align-items-center gap-2">
              <label htmlFor="sortSelect" className="small text-body-secondary mb-0">
                Sort:
              </label>
              <select
                id="sortSelect"
                className="form-select form-select-sm"
                style={{ width: "auto" }}
                value={sortOption}
                onChange={(e) => setSortOption(e.target.value)}
              >
                <option value="id:asc">Featured</option>
                <option value="price:asc">Price: Low to High</option>
                <option value="price:desc">Price: High to Low</option>
                <option value="name:asc">Name: A to Z</option>
                <option value="releaseDate:desc">Newest</option>
              </select>
            </div>
          </div>
        </div>

        <div className="category-pills" role="group" aria-label="Filter by category">
          {CATEGORIES.map((category) => {
            const active = selectedCategory === category;
            return (
              <button
                key={category || "all"}
                type="button"
                className={`category-pill ${active ? "is-active" : ""}`}
                onClick={() => onSelectCategory(category)}
              >
                {category || "All"}
              </button>
            );
          })}
        </div>
      </div>

      {data.length === 0 ? (
        <div className="surface-card empty-state">
          <i className="bi bi-box-seam" aria-hidden="true"></i>
          <h2 className="h5 mb-2">No matching products</h2>
          <p className="text-body-secondary mb-3">
            Try clearing your category or stock filters to see all items.
          </p>
          {(selectedCategory || inStockOnly) && (
            <button
              type="button"
              className="btn btn-primary btn-sm"
              onClick={() => {
                onSelectCategory("");
                setInStockOnly(false);
              }}
            >
              Reset filters
            </button>
          )}
        </div>
      ) : (
        <div className="product-grid">
          {data.map((product) => {
            const {
              id,
              brand,
              name,
              description,
              category,
              price,
              productAvailable,
              stockQuantity,
              imageUrl,
            } = product;
            const isAdded = recentlyAddedId === id;

            return (
              <article className="product-tile" key={id}>
                <Link to={`/product/${id}`} className="product-tile__link">
                  <div className="product-tile__image-wrap">
                    <img
                      src={imageUrl || unplugged}
                      alt={name}
                      loading="lazy"
                    />
                    <span className="product-tile__category-badge">{category}</span>
                    {!productAvailable ? (
                      <span className="product-tile__status-badge badge text-bg-danger">
                        Out of stock
                      </span>
                    ) : stockQuantity <= 10 ? (
                      <span className="product-tile__status-badge badge text-bg-warning">
                        Only {stockQuantity} left
                      </span>
                    ) : null}
                  </div>
                  <div className="product-tile__body">
                    <span className="product-tile__brand">{brand}</span>
                    <h2 className="product-tile__name">{name}</h2>
                    <p className="product-tile__desc">{description}</p>
                    <div className="product-tile__footer">
                      <span className="product-tile__price">
                        {formatPrice(price)}
                      </span>
                      <button
                        type="button"
                        className="product-tile__cta"
                        onClick={(e) => handleAddToCart(e, product)}
                        disabled={!productAvailable}
                      >
                        {!productAvailable ? (
                          "Sold out"
                        ) : isAdded ? (
                          <>
                            <i className="bi bi-check2 me-1" aria-hidden="true"></i>
                            Added
                          </>
                        ) : (
                          <>
                            <i className="bi bi-bag-plus me-1" aria-hidden="true"></i>
                            Add
                          </>
                        )}
                      </button>
                    </div>
                  </div>
                </Link>
              </article>
            );
          })}
        </div>
      )}

      {pageInfo.totalPages > 1 && (
        <nav
          aria-label="Catalog pagination"
          className="d-flex justify-content-center align-items-center gap-3 pt-4"
        >
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            disabled={pageInfo.first}
            onClick={() =>
              setPageState({ filterKey, page: Math.max(0, currentPage - 1) })
            }
          >
            <i className="bi bi-chevron-left me-1" aria-hidden="true"></i>
            Previous
          </button>
          <span className="small text-body-secondary">
            Page {pageInfo.page + 1} of {pageInfo.totalPages}
          </span>
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            disabled={pageInfo.last}
            onClick={() => setPageState({ filterKey, page: currentPage + 1 })}
          >
            Next
            <i className="bi bi-chevron-right ms-1" aria-hidden="true"></i>
          </button>
        </nav>
      )}
    </div>
  );
};

export default Home;
