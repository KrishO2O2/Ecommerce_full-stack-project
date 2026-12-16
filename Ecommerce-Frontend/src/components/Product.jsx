import { Link, useNavigate, useParams } from "react-router-dom";
import { useContext, useEffect, useState } from "react";
import AppContext from "../Context/Context";
import { useAuth } from "../hooks/useAuth";
import API from "../axios";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";

const Product = () => {
  const { id } = useParams();
  const { addToCart, removeFromCart, refreshData, cartError, clearCartError } =
    useContext(AppContext);
  const { isAdmin } = useAuth();
  const [product, setProduct] = useState(null);
  const [error, setError] = useState("");
  const [addedFeedback, setAddedFeedback] = useState(false);
  const navigate = useNavigate();

  useEffect(() => {
    let ignore = false;
    const fetchProduct = async () => {
      try {
        const response = await API.get(`/products/${id}`);
        if (!ignore) {
          setProduct(response.data);
          setError("");
        }
      } catch (err) {
        console.error("Error fetching product:", err);
        if (!ignore) {
          setError(err.response?.data?.detail || "Product not found");
        }
      }
    };

    fetchProduct();
    return () => {
      ignore = true;
    };
  }, [id]);

  const deleteProduct = async () => {
    if (!window.confirm(`Delete "${product.name}"? This cannot be undone.`)) {
      return;
    }
    try {
      await API.delete(`/products/${id}`);
      removeFromCart(Number(id));
      refreshData();
      navigate("/");
    } catch (err) {
      console.error("Error deleting product:", err);
      alert(err.response?.data?.detail || "Error deleting product");
    }
  };

  const handleAddToCart = async () => {
    const added = await addToCart(product);
    if (added) {
      setAddedFeedback(true);
      setTimeout(() => setAddedFeedback(false), 1200);
    }
  };

  if (error) {
    return (
      <div className="container py-5">
        <div className="surface-card empty-state mx-auto" style={{ maxWidth: "520px" }}>
          <i className="bi bi-exclamation-circle" aria-hidden="true"></i>
          <h2 className="h5 mb-2">{error}</h2>
          <Link to="/" className="btn btn-primary btn-sm mt-2">
            Back to catalog
          </Link>
        </div>
      </div>
    );
  }

  if (!product) {
    return (
      <div className="container py-5 text-center">
        <div className="spinner-border text-primary" role="status">
          <span className="visually-hidden">Loading...</span>
        </div>
      </div>
    );
  }

  return (
    <div className="container py-4">
      <nav aria-label="Breadcrumb" className="mb-4">
        <ol className="breadcrumb small mb-0">
          <li className="breadcrumb-item">
            <Link to="/">Home</Link>
          </li>
          <li className="breadcrumb-item">{product.category}</li>
          <li className="breadcrumb-item active" aria-current="page">
            {product.name}
          </li>
        </ol>
      </nav>

      <div className="surface-card p-3 p-md-4 p-lg-5">
        <div className="row g-4 g-lg-5 align-items-start">
          <div className="col-lg-6">
            <div className="detail-image-frame">
              <img
                src={product.imageUrl || unplugged}
                alt={product.imageName || product.name}
              />
            </div>
          </div>

          <div className="col-lg-6 d-flex flex-column gap-3">
            <div className="d-flex align-items-center justify-content-between flex-wrap gap-2">
              <span className="badge text-bg-primary-subtle text-primary-emphasis px-3 py-2 rounded-pill">
                {product.category}
              </span>
              <span className="small text-body-secondary">
                Listed{" "}
                {product.releaseDate
                  ? new Date(product.releaseDate).toLocaleDateString()
                  : "N/A"}
              </span>
            </div>

            <div>
              <div className="text-uppercase small fw-semibold text-body-secondary mb-1">
                {product.brand}
              </div>
              <h1 className="h2 fw-bold mb-0">{product.name}</h1>
            </div>

            <div className="d-flex align-items-center gap-3 flex-wrap">
              <span className="h2 fw-bold mb-0">{formatPrice(product.price)}</span>
              {product.productAvailable ? (
                <span className="badge text-bg-success-subtle text-success-emphasis px-3 py-2">
                  In Stock ({product.stockQuantity} available)
                </span>
              ) : (
                <span className="badge text-bg-danger-subtle text-danger-emphasis px-3 py-2">
                  Out of Stock
                </span>
              )}
            </div>

            <hr className="my-1" />

            <div>
              <h2 className="h6 text-uppercase text-body-secondary mb-2">
                Description
              </h2>
              <p className="mb-0" style={{ lineHeight: 1.65 }}>
                {product.description}
              </p>
            </div>

            <div className="d-flex flex-wrap gap-2 pt-2">
              {cartError && (
                <div className="alert alert-warning w-100 py-2 small d-flex justify-content-between align-items-center mb-2" role="alert">
                  <span>{cartError}</span>
                  <button
                    type="button"
                    className="btn-close btn-sm"
                    aria-label="Dismiss cart alert"
                    onClick={clearCartError}
                  ></button>
                </div>
              )}
              <button
                type="button"
                className="btn btn-primary btn-lg px-4"
                onClick={handleAddToCart}
                disabled={!product.productAvailable}
              >
                {!product.productAvailable ? (
                  "Out of Stock"
                ) : addedFeedback ? (
                  <>
                    <i className="bi bi-check2 me-2" aria-hidden="true"></i>
                    Added to Cart
                  </>
                ) : (
                  <>
                    <i className="bi bi-bag-plus me-2" aria-hidden="true"></i>
                    Add to Cart
                  </>
                )}
              </button>

              <Link to="/cart" className="btn btn-outline-secondary btn-lg">
                View Cart
              </Link>
            </div>

            {isAdmin && (
              <div className="d-flex flex-wrap gap-2 pt-3 border-top mt-2">
                <button
                  type="button"
                  className="btn btn-outline-primary btn-sm"
                  onClick={() => navigate(`/product/update/${id}`)}
                >
                  <i className="bi bi-pencil me-1" aria-hidden="true"></i>
                  Edit Product
                </button>
                <button
                  type="button"
                  className="btn btn-outline-danger btn-sm"
                  onClick={deleteProduct}
                >
                  <i className="bi bi-trash3 me-1" aria-hidden="true"></i>
                  Delete Product
                </button>
              </div>
            )}
          </div>
        </div>
      </div>
    </div>
  );
};

export default Product;
