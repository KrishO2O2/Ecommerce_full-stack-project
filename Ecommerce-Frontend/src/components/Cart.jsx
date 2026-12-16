import { Link, useNavigate } from "react-router-dom";
import { useContext, useEffect, useState } from "react";
import AppContext from "../Context/Context";
import { useAuth } from "../hooks/useAuth";
import API from "../axios";
import CheckoutPopup from "./CheckoutPopup";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";

const Cart = () => {
  const { cart, removeFromCart, clearCart } = useContext(AppContext);
  const { isAuthenticated, isAdmin } = useAuth();
  const navigate = useNavigate();
  const [fetchedItems, setFetchedItems] = useState([]);
  const [showModal, setShowModal] = useState(false);
  const [checkingOut, setCheckingOut] = useState(false);

  const cartItems = cart.length === 0 ? [] : fetchedItems;

  const totalPrice = cartItems.reduce(
    (acc, item) => acc + Number(item.price) * item.quantity,
    0
  );

  useEffect(() => {
    if (!cart.length) {
      return;
    }
    let ignore = false;
    const syncCartProducts = async () => {
      try {
        const refreshed = await Promise.all(
          cart.map(async (item) => {
            try {
              const res = await API.get(`/products/${item.id}`);
              return { ...res.data, quantity: item.quantity };
            } catch {
              return null;
            }
          })
        );
        if (!ignore) {
          setFetchedItems(refreshed.filter(Boolean));
        }
      } catch (error) {
        console.error("Error fetching cart product data:", error);
      }
    };

    syncCartProducts();

    return () => {
      ignore = true;
    };
  }, [cart]);

  const handleIncreaseQuantity = (itemId) => {
    const newCartItems = cartItems.map((item) => {
      if (item.id === itemId) {
        if (item.quantity < item.stockQuantity) {
          return { ...item, quantity: item.quantity + 1 };
        }
        alert("Cannot add more than available stock");
      }
      return item;
    });
    setFetchedItems(newCartItems);
  };

  const handleDecreaseQuantity = (itemId) => {
    const newCartItems = cartItems.map((item) =>
      item.id === itemId
        ? { ...item, quantity: Math.max(item.quantity - 1, 1) }
        : item
    );
    setFetchedItems(newCartItems);
  };

  const handleRemoveFromCart = (itemId) => {
    removeFromCart(itemId);
    setFetchedItems((prev) => prev.filter((item) => item.id !== itemId));
  };

  const handleCheckout = async () => {
    if (!isAuthenticated) {
      setShowModal(false);
      navigate("/login", { state: { from: { pathname: "/cart" } } });
      return;
    }
    if (!isAdmin) {
      alert("Server-side user checkout (Orders API) will be enabled in Phase 4. Currently catalog updates require an ADMIN account.");
      setShowModal(false);
      return;
    }
    setCheckingOut(true);
    try {
      for (const item of cartItems) {
        const updatedStockQuantity = Math.max(0, item.stockQuantity - item.quantity);
        const updatedProductData = {
          name: item.name,
          description: item.description,
          brand: item.brand,
          price: item.price,
          category: item.category,
          releaseDate: item.releaseDate,
          productAvailable: updatedStockQuantity > 0,
          stockQuantity: updatedStockQuantity,
        };

        const cartProduct = new FormData();
        cartProduct.append(
          "product",
          new Blob([JSON.stringify(updatedProductData)], { type: "application/json" })
        );

        await API.put(`/products/${item.id}`, cartProduct);
      }
      clearCart();
      setFetchedItems([]);
      setShowModal(false);
    } catch (error) {
      console.error("Error during checkout", error);
      alert(error.response?.data?.detail || "Checkout failed");
    } finally {
      setCheckingOut(false);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex justify-content-between align-items-center mb-4">
        <h1 className="h3 fw-bold mb-0">Shopping Bag</h1>
        {cartItems.length > 0 && (
          <Link to="/" className="btn btn-outline-secondary btn-sm">
            Continue shopping
          </Link>
        )}
      </div>

      {cartItems.length === 0 ? (
        <div className="surface-card empty-state mx-auto" style={{ maxWidth: "520px" }}>
          <i className="bi bi-cart-x" aria-hidden="true"></i>
          <h2 className="h5 mb-2">Your cart is empty</h2>
          <p className="text-body-secondary mb-3">
            Looks like you haven't added anything yet.
          </p>
          <Link to="/" className="btn btn-primary px-4">
            Browse Products
          </Link>
        </div>
      ) : (
        <div className="row g-4 align-items-start">
          <div className="col-lg-8">
            <div className="surface-card divide-y">
              {cartItems.map((item, idx) => (
                <div
                  key={item.id}
                  className={`p-3 p-md-4 d-flex flex-wrap align-items-center gap-3 ${
                    idx > 0 ? "border-top" : ""
                  }`}
                >
                  <Link to={`/product/${item.id}`}>
                    <img
                      src={item.imageUrl || unplugged}
                      alt={item.name}
                      className="cart-thumb"
                    />
                  </Link>

                  <div className="flex-grow-1 min-w-0">
                    <div className="small text-uppercase text-body-secondary fw-semibold">
                      {item.brand}
                    </div>
                    <Link
                      to={`/product/${item.id}`}
                      className="fw-semibold text-decoration-none text-reset d-block text-truncate"
                    >
                      {item.name}
                    </Link>
                    <div className="small text-body-secondary">
                      {formatPrice(item.price)} each
                    </div>
                  </div>

                  <div className="qty-stepper">
                    <button
                      type="button"
                      aria-label={`Decrease quantity for ${item.name}`}
                      onClick={() => handleDecreaseQuantity(item.id)}
                      disabled={item.quantity <= 1}
                    >
                      <i className="bi bi-dash" aria-hidden="true"></i>
                    </button>
                    <span>{item.quantity}</span>
                    <button
                      type="button"
                      aria-label={`Increase quantity for ${item.name}`}
                      onClick={() => handleIncreaseQuantity(item.id)}
                    >
                      <i className="bi bi-plus" aria-hidden="true"></i>
                    </button>
                  </div>

                  <div
                    className="fw-bold text-end"
                    style={{ minWidth: "90px" }}
                  >
                    {formatPrice(item.price * item.quantity)}
                  </div>

                  <button
                    type="button"
                    className="btn btn-outline-danger btn-sm"
                    aria-label={`Remove ${item.name} from cart`}
                    onClick={() => handleRemoveFromCart(item.id)}
                  >
                    <i className="bi bi-trash3" aria-hidden="true"></i>
                  </button>
                </div>
              ))}
            </div>
          </div>

          <div className="col-lg-4">
            <div className="surface-card p-4">
              <h2 className="h5 fw-bold mb-3">Order Summary</h2>
              <div className="d-flex justify-content-between mb-2 small text-body-secondary">
                <span>Subtotal</span>
                <span>{formatPrice(totalPrice)}</span>
              </div>
              <div className="d-flex justify-content-between mb-3 small text-body-secondary">
                <span>Shipping</span>
                <span className="text-success fw-medium">Free</span>
              </div>
              <hr />
              <div className="d-flex justify-content-between align-items-center mb-4">
                <span className="fw-bold">Total</span>
                <span className="h4 fw-bold mb-0">{formatPrice(totalPrice)}</span>
              </div>
              <button
                type="button"
                className="btn btn-primary w-100 py-2 fw-semibold"
                onClick={() => setShowModal(true)}
              >
                Checkout
              </button>
            </div>
          </div>
        </div>
      )}

      <CheckoutPopup
        show={showModal}
        handleClose={() => setShowModal(false)}
        cartItems={cartItems}
        totalPrice={totalPrice}
        handleCheckout={handleCheckout}
        checkingOut={checkingOut}
      />
    </div>
  );
};

export default Cart;
