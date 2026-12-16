import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import API from "../axios";

const formatProblemMessage = (error, fallback) => {
  const data = error?.response?.data;
  if (data?.errors && typeof data.errors === "object") {
    return Object.entries(data.errors)
      .map(([field, msg]) => `${field}: ${msg}`)
      .join(" | ");
  }
  return data?.detail || fallback;
};

const AddProduct = () => {
  const navigate = useNavigate();
  const [product, setProduct] = useState({
    name: "",
    brand: "",
    description: "",
    price: "",
    category: "",
    stockQuantity: "",
    releaseDate: "",
    productAvailable: true,
  });
  const [image, setImage] = useState(null);
  const [previewUrl, setPreviewUrl] = useState("");
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");
  const previewRef = useRef("");

  useEffect(() => {
    return () => {
      if (previewRef.current) {
        URL.revokeObjectURL(previewRef.current);
      }
    };
  }, []);

  const handleInputChange = (e) => {
    const { name, value } = e.target;
    setProduct((prev) => ({ ...prev, [name]: value }));
    if (errorMessage) setErrorMessage("");
  };

  const handleImageChange = (e) => {
    const file = e.target.files[0] || null;
    if (previewRef.current) {
      URL.revokeObjectURL(previewRef.current);
      previewRef.current = "";
    }
    setImage(file);
    if (file) {
      const nextUrl = URL.createObjectURL(file);
      previewRef.current = nextUrl;
      setPreviewUrl(nextUrl);
    } else {
      setPreviewUrl("");
    }
    if (errorMessage) setErrorMessage("");
  };

  const submitHandler = (event) => {
    event.preventDefault();
    if (!image) {
      setErrorMessage("Please select a product image (PNG, JPEG, or WebP).");
      return;
    }

    setSubmitting(true);
    setErrorMessage("");

    const payload = {
      ...product,
      price: product.price === "" ? null : Number(product.price),
      stockQuantity: product.stockQuantity === "" ? null : Number(product.stockQuantity),
      releaseDate: product.releaseDate || null,
    };
    const formData = new FormData();
    formData.append("imageFile", image);
    formData.append(
      "product",
      new Blob([JSON.stringify(payload)], { type: "application/json" })
    );

    API.post("/products", formData)
      .then((response) => {
        navigate(`/product/${response.data.id}`);
      })
      .catch((error) => {
        console.error("Error adding product:", error);
        setErrorMessage(formatProblemMessage(error, "Error adding product"));
      })
      .finally(() => {
        setSubmitting(false);
      });
  };

  return (
    <div className="container py-4">
      <div className="surface-card p-4 p-md-5 mx-auto" style={{ maxWidth: "760px" }}>
        <div className="d-flex justify-content-between align-items-center mb-4">
          <div>
            <h1 className="h3 fw-bold mb-1">Add New Product</h1>
            <p className="text-body-secondary small mb-0">
              Publish a new item to the store catalog
            </p>
          </div>
          <Link to="/" className="btn btn-outline-secondary btn-sm">
            Cancel
          </Link>
        </div>

        {errorMessage && (
          <div className="alert alert-danger" role="alert" aria-live="polite">
            {errorMessage}
          </div>
        )}

        <form className="row g-3" onSubmit={submitHandler}>
          <div className="col-md-6">
            <label htmlFor="name" className="form-label fw-medium">
              Name <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              type="text"
              className="form-control"
              id="name"
              name="name"
              placeholder="e.g., MacBook Air M3"
              onChange={handleInputChange}
              value={product.name}
              required
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="brand" className="form-label fw-medium">
              Brand <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              type="text"
              id="brand"
              name="brand"
              className="form-control"
              placeholder="e.g., Apple"
              value={product.brand}
              onChange={handleInputChange}
              required
            />
          </div>

          <div className="col-12">
            <label htmlFor="description" className="form-label fw-medium">
              Description <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <textarea
              className="form-control"
              id="description"
              name="description"
              rows={3}
              placeholder="Highlight key specifications and features..."
              value={product.description}
              onChange={handleInputChange}
              required
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="price" className="form-label fw-medium">
              Price (INR) <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              type="number"
              step="0.01"
              min="0.01"
              className="form-control"
              placeholder="49999"
              onChange={handleInputChange}
              value={product.price}
              name="price"
              id="price"
              required
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="category" className="form-label fw-medium">
              Category <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <select
              className="form-select"
              value={product.category}
              onChange={handleInputChange}
              name="category"
              id="category"
              required
            >
              <option value="">Select category</option>
              <option value="Laptop">Laptop</option>
              <option value="Headphone">Headphone</option>
              <option value="Mobile">Mobile</option>
              <option value="Electronics">Electronics</option>
              <option value="Toys">Toys</option>
              <option value="Fashion">Fashion</option>
            </select>
          </div>

          <div className="col-md-6">
            <label htmlFor="stockQuantity" className="form-label fw-medium">
              Stock Quantity <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              type="number"
              min="0"
              className="form-control"
              placeholder="10"
              onChange={handleInputChange}
              value={product.stockQuantity}
              name="stockQuantity"
              id="stockQuantity"
              required
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="releaseDate" className="form-label fw-medium">
              Release Date
            </label>
            <input
              type="date"
              className="form-control"
              value={product.releaseDate}
              name="releaseDate"
              onChange={handleInputChange}
              id="releaseDate"
            />
          </div>

          <div className="col-12">
            <label htmlFor="imageFile" className="form-label fw-medium">
              Product Image (PNG, JPEG, or WebP) <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              id="imageFile"
              className="form-control"
              type="file"
              accept="image/png,image/jpeg,image/webp"
              onChange={handleImageChange}
              required
            />
            {previewUrl && (
              <div className="mt-3">
                <img
                  src={previewUrl}
                  alt="Selected product preview"
                  className="form-preview-img"
                />
              </div>
            )}
          </div>

          <div className="col-12">
            <div className="form-check">
              <input
                className="form-check-input"
                type="checkbox"
                name="productAvailable"
                id="gridCheck"
                checked={product.productAvailable}
                onChange={(e) =>
                  setProduct((prev) => ({
                    ...prev,
                    productAvailable: e.target.checked,
                  }))
                }
              />
              <label htmlFor="gridCheck" className="form-check-label">
                Available for purchase
              </label>
            </div>
          </div>

          <div className="col-12 pt-2 d-flex gap-2">
            <button
              type="submit"
              className="btn btn-primary px-4"
              disabled={submitting}
            >
              {submitting ? "Publishing..." : "Publish Product"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default AddProduct;
