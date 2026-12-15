import { useEffect, useRef, useState } from "react";
import { Link, useNavigate, useParams } from "react-router-dom";
import API from "../axios";
import unplugged from "../assets/unplugged.png";

const formatProblemMessage = (error, fallback) => {
  const data = error?.response?.data;
  if (data?.errors && typeof data.errors === "object") {
    return Object.entries(data.errors)
      .map(([field, msg]) => `${field}: ${msg}`)
      .join(" | ");
  }
  return data?.detail || fallback;
};

const UpdateProduct = () => {
  const { id } = useParams();
  const navigate = useNavigate();
  const [product, setProduct] = useState({});
  const [image, setImage] = useState(null);
  const [previewUrl, setPreviewUrl] = useState("");
  const [loading, setLoading] = useState(true);
  const [submitting, setSubmitting] = useState(false);
  const [errorMessage, setErrorMessage] = useState("");
  const objectUrlRef = useRef("");
  const [updateProduct, setUpdateProduct] = useState({
    name: "",
    description: "",
    brand: "",
    price: "",
    category: "",
    releaseDate: "",
    productAvailable: false,
    stockQuantity: "",
  });

  useEffect(() => {
    let ignore = false;
    const fetchProduct = async () => {
      try {
        const response = await API.get(`/products/${id}`);
        if (!ignore) {
          const data = response.data;
          setProduct(data);
          setPreviewUrl(data.imageUrl || "");
          setUpdateProduct({
            name: data.name || "",
            description: data.description || "",
            brand: data.brand || "",
            price: data.price ?? "",
            category: data.category || "",
            releaseDate: data.releaseDate || "",
            productAvailable: Boolean(data.productAvailable),
            stockQuantity: data.stockQuantity ?? 0,
          });
        }
      } catch (error) {
        console.error("Error fetching product:", error);
        if (!ignore) {
          setErrorMessage(error.response?.data?.detail || "Failed to load product.");
        }
      } finally {
        if (!ignore) {
          setLoading(false);
        }
      }
    };

    fetchProduct();
    return () => {
      ignore = true;
    };
  }, [id]);

  useEffect(() => {
    return () => {
      if (objectUrlRef.current) {
        URL.revokeObjectURL(objectUrlRef.current);
      }
    };
  }, []);

  const handleSubmit = async (e) => {
    e.preventDefault();
    setSubmitting(true);
    setErrorMessage("");

    const payload = {
      name: updateProduct.name,
      description: updateProduct.description,
      brand: updateProduct.brand,
      price: updateProduct.price === "" ? null : Number(updateProduct.price),
      category: updateProduct.category,
      releaseDate: updateProduct.releaseDate || null,
      productAvailable: Boolean(updateProduct.productAvailable),
      stockQuantity:
        updateProduct.stockQuantity === ""
          ? null
          : Number(updateProduct.stockQuantity),
    };

    const formData = new FormData();
    if (image) {
      formData.append("imageFile", image);
    }
    formData.append(
      "product",
      new Blob([JSON.stringify(payload)], { type: "application/json" })
    );

    API.put(`/products/${id}`, formData)
      .then((_response) => {
        navigate(`/product/${id}`);
      })
      .catch((error) => {
        console.error("Error updating product:", error);
        setErrorMessage(
          formatProblemMessage(error, "Failed to update product. Please try again.")
        );
      })
      .finally(() => {
        setSubmitting(false);
      });
  };

  const handleChange = (e) => {
    const { name, value } = e.target;
    setUpdateProduct((prev) => ({ ...prev, [name]: value }));
    if (errorMessage) setErrorMessage("");
  };

  const handleImageChange = (e) => {
    const file = e.target.files[0] || null;
    if (objectUrlRef.current) {
      URL.revokeObjectURL(objectUrlRef.current);
      objectUrlRef.current = "";
    }
    setImage(file);
    if (file) {
      const nextUrl = URL.createObjectURL(file);
      objectUrlRef.current = nextUrl;
      setPreviewUrl(nextUrl);
    } else {
      setPreviewUrl(product.imageUrl || "");
    }
  };

  if (loading) {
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
      <div className="surface-card p-4 p-md-5 mx-auto" style={{ maxWidth: "760px" }}>
        <div className="d-flex justify-content-between align-items-center mb-4">
          <div>
            <h1 className="h3 fw-bold mb-1">Update Product</h1>
            <p className="text-body-secondary small mb-0">
              Leave image blank to keep the existing product photo
            </p>
          </div>
          <Link to={`/product/${id}`} className="btn btn-outline-secondary btn-sm">
            Cancel
          </Link>
        </div>

        {errorMessage && (
          <div className="alert alert-danger" role="alert" aria-live="polite">
            {errorMessage}
          </div>
        )}

        <form className="row g-3" onSubmit={handleSubmit}>
          <div className="col-md-6">
            <label htmlFor="name" className="form-label fw-medium">
              Name <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              type="text"
              className="form-control"
              id="name"
              placeholder={product.name}
              value={updateProduct.name}
              onChange={handleChange}
              name="name"
              required
            />
          </div>

          <div className="col-md-6">
            <label htmlFor="brand" className="form-label fw-medium">
              Brand <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <input
              type="text"
              name="brand"
              className="form-control"
              placeholder={product.brand}
              value={updateProduct.brand}
              onChange={handleChange}
              id="brand"
              required
            />
          </div>

          <div className="col-12">
            <label htmlFor="description" className="form-label fw-medium">
              Description <span className="text-danger" aria-hidden="true">*</span>
            </label>
            <textarea
              className="form-control"
              rows={3}
              placeholder={product.description}
              name="description"
              onChange={handleChange}
              value={updateProduct.description}
              id="description"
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
              onChange={handleChange}
              value={updateProduct.price}
              placeholder={product.price}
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
              value={updateProduct.category}
              onChange={handleChange}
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
              onChange={handleChange}
              placeholder={product.stockQuantity}
              value={updateProduct.stockQuantity}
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
              onChange={handleChange}
              value={updateProduct.releaseDate || ""}
              name="releaseDate"
              id="releaseDate"
            />
          </div>

          <div className="col-12">
            <label htmlFor="imageUrl" className="form-label fw-medium">
              Replace Product Image (optional)
            </label>
            <img
              src={previewUrl || unplugged}
              alt={product.imageName || product.name}
              className="form-preview-img mb-2"
            />
            <input
              className="form-control"
              type="file"
              accept="image/png,image/jpeg,image/webp"
              onChange={handleImageChange}
              name="imageUrl"
              id="imageUrl"
            />
          </div>

          <div className="col-12">
            <div className="form-check">
              <input
                className="form-check-input"
                type="checkbox"
                name="productAvailable"
                id="gridCheck"
                checked={updateProduct.productAvailable}
                onChange={(e) =>
                  setUpdateProduct((prev) => ({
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

          <div className="col-12 pt-2">
            <button
              type="submit"
              className="btn btn-primary px-4"
              disabled={submitting}
            >
              {submitting ? "Saving..." : "Save Changes"}
            </button>
          </div>
        </form>
      </div>
    </div>
  );
};

export default UpdateProduct;
