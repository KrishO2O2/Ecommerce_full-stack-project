import { useCallback, useEffect, useState } from "react";
import { Link } from "react-router-dom";
import API from "../axios";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";
import { formatProblemMessage } from "../utils/problemDetail";

const AdminProducts = () => {
  const [products, setProducts] = useState([]);
  const [pageInfo, setPageInfo] = useState({
    page: 0,
    totalPages: 0,
    totalElements: 0,
    first: true,
    last: true,
  });
  const [page, setPage] = useState(0);
  const [loading, setLoading] = useState(true);
  const [errorMessage, setErrorMessage] = useState("");
  const [deletingId, setDeletingId] = useState(null);

  const fetchProductsPage = useCallback(async (pageNumber) => {
    const response = await API.get("/products", {
      params: { page: pageNumber, size: 12, sortBy: "id", sortDir: "asc" },
    });
    const data = response.data;
    return {
      content: data.content || [],
      pageInfo: {
        page: data.page ?? 0,
        totalPages: data.totalPages ?? 0,
        totalElements: data.totalElements ?? 0,
        first: data.first ?? true,
        last: data.last ?? true,
      },
    };
  }, []);

  useEffect(() => {
    let cancelled = false;
    (async () => {
      try {
        const result = await fetchProductsPage(page);
        if (!cancelled) {
          setProducts(result.content);
          setPageInfo(result.pageInfo);
          setErrorMessage("");
        }
      } catch (error) {
        if (!cancelled) {
          setErrorMessage(formatProblemMessage(error, "Failed to load catalog products."));
        }
      } finally {
        if (!cancelled) {
          setLoading(false);
        }
      }
    })();
    return () => {
      cancelled = true;
    };
  }, [fetchProductsPage, page]);

  const goToPage = (nextPage) => {
    setLoading(true);
    setErrorMessage("");
    setPage(nextPage);
  };

  const handleDelete = async (product) => {
    if (!window.confirm(`Delete "${product.name}"? This cannot be undone.`)) {
      return;
    }
    setDeletingId(product.id);
    setErrorMessage("");
    try {
      await API.delete(`/products/${product.id}`);
      const result = await fetchProductsPage(page);
      setProducts(result.content);
      setPageInfo(result.pageInfo);
    } catch (error) {
      setErrorMessage(formatProblemMessage(error, "Unable to delete product."));
    } finally {
      setDeletingId(null);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h1 className="h3 fw-bold mb-1">Admin · Product Management</h1>
          <p className="text-body-secondary small mb-0">
            {pageInfo.totalElements} products in catalog
          </p>
        </div>
        <Link to="/add_product" className="btn btn-primary">
          <i className="bi bi-plus-lg me-2" aria-hidden="true"></i>
          Add Product
        </Link>
      </div>

      {errorMessage && (
        <div className="alert alert-danger" role="alert" aria-live="polite">
          {errorMessage}
        </div>
      )}

      <div className="surface-card overflow-hidden">
        {loading ? (
          <div className="p-5 text-center">
            <div className="spinner-border text-primary" role="status">
              <span className="visually-hidden">Loading products...</span>
            </div>
          </div>
        ) : products.length === 0 ? (
          <div className="empty-state">
            <i className="bi bi-box-seam" aria-hidden="true"></i>
            <h2 className="h5 mb-2">No products found</h2>
            <Link to="/add_product" className="btn btn-primary btn-sm mt-2">
              Create first product
            </Link>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table table-hover align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col" className="ps-4">Product</th>
                  <th scope="col">Category</th>
                  <th scope="col">Price</th>
                  <th scope="col">Stock</th>
                  <th scope="col">Status</th>
                  <th scope="col" className="text-end pe-4">Actions</th>
                </tr>
              </thead>
              <tbody>
                {products.map((item) => (
                  <tr key={item.id}>
                    <td className="ps-4">
                      <div className="d-flex align-items-center gap-3">
                        <img
                          src={item.imageUrl || unplugged}
                          alt=""
                          style={{
                            width: "52px",
                            height: "40px",
                            objectFit: "cover",
                            borderRadius: "8px",
                          }}
                        />
                        <div className="min-w-0">
                          <Link
                            to={`/product/${item.id}`}
                            className="fw-semibold text-decoration-none text-reset d-block text-truncate"
                            style={{ maxWidth: "260px" }}
                          >
                            {item.name}
                          </Link>
                          <span className="small text-body-secondary">{item.brand}</span>
                        </div>
                      </div>
                    </td>
                    <td>
                      <span className="badge text-bg-secondary">{item.category}</span>
                    </td>
                    <td className="fw-semibold">{formatPrice(item.price)}</td>
                    <td>{item.stockQuantity}</td>
                    <td>
                      {item.productAvailable ? (
                        <span className="badge text-bg-success-subtle text-success-emphasis">
                          Available
                        </span>
                      ) : (
                        <span className="badge text-bg-danger-subtle text-danger-emphasis">
                          Out of stock
                        </span>
                      )}
                    </td>
                    <td className="text-end pe-4">
                      <div className="d-inline-flex gap-2">
                        <Link
                          to={`/product/update/${item.id}`}
                          className="btn btn-outline-primary btn-sm"
                        >
                          Edit
                        </Link>
                        <button
                          type="button"
                          className="btn btn-outline-danger btn-sm"
                          disabled={deletingId === item.id}
                          onClick={() => handleDelete(item)}
                        >
                          {deletingId === item.id ? "Deleting..." : "Delete"}
                        </button>
                      </div>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {pageInfo.totalPages > 1 && (
        <nav
          aria-label="Admin catalog pagination"
          className="d-flex justify-content-center align-items-center gap-3 pt-4"
        >
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            disabled={pageInfo.first}
            onClick={() => goToPage(Math.max(0, page - 1))}
          >
            Previous
          </button>
          <span className="small text-body-secondary">
            Page {pageInfo.page + 1} of {pageInfo.totalPages}
          </span>
          <button
            type="button"
            className="btn btn-outline-primary btn-sm"
            disabled={pageInfo.last}
            onClick={() => goToPage(page + 1)}
          >
            Next
          </button>
        </nav>
      )}
    </div>
  );
};

export default AdminProducts;
