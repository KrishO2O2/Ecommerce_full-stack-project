import { Link, useNavigate } from "react-router-dom";
import { useContext, useEffect, useState } from "react";
import AppContext from "../Context/Context";
import { useAuth } from "../hooks/useAuth";
import API from "../axios";
import CheckoutPopup from "./CheckoutPopup";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";
import { formatProblemMessage } from "../utils/problemDetail";

const generateIdempotencyKey = () =>
  typeof crypto !== "undefined" && typeof crypto.randomUUID === "function"
    ? crypto.randomUUID()
    : `checkout-${Date.now()}-${Math.random().toString(36).slice(2)}`;

const Cart = () => {
  const {
    cart,
    cartError,
    clearCartError,
    updateCartQuantity,
    removeFromCart,
    syncCartAfterCheckout,
    refreshData,
  } = useContext(AppContext);
  const { isAuthenticated } = useAuth();
  const navigate = useNavigate();

  const [guestLiveMap, setGuestLiveMap] = useState({});
  const [showModal, setShowModal] = useState(false);
  const [idempotencyKey, setIdempotencyKey] = useState("");
  const [checkingOut, setCheckingOut] = useState(false);
  const [checkoutError, setCheckoutError] = useState("");

  useEffect(() => {
    clearCartError();
  }, [clearCartError]);

  // For unauthenticated guest carts persisted in localStorage, verify live price/stock from API.
  useEffect(() => {
    if (isAuthenticated || cart.length === 0) {
      return;
    }
    let ignore = false;
    (async () => {
      const entries = await Promise.all(
        cart.map(async (item) => {
          try {
            const res = await API.get(`/products/${item.id}`);
            return [item.id, res.data];
          } catch {
            return null;
          }
        })
      );
      if (!ignore) {
        const nextMap = {};
        for (const entry of entries) {
          if (entry) {
            nextMap[entry[0]] = entry[1];
          }
        }
        setGuestLiveMap(nextMap);
      }
    })();

    return () => {
      ignore = true;
    };
  }, [isAuthenticated, cart]);

  const cartItems = isAuthenticated
    ? cart
    : cart.map((item) => {
        const live = guestLiveMap[item.id];
        return live
          ? {
              ...item,
              name: live.name,
              brand: live.brand,
              price: Number(live.price),
              stockQuantity: live.stockQuantity,
              productAvailable: live.productAvailable,
              imageUrl: live.imageUrl,
            }
          : item;
      });

  const totalPrice = cartItems.reduce(
    (acc, item) => acc + Number(item.price) * item.quantity,
    0
  );

  const handleOpenCheckout = () => {
    setCheckoutError("");
    clearCartError();
    if (!isAuthenticated) {
      navigate("/login", { state: { from: { pathname: "/cart" } } });
      return;
    }
    setIdempotencyKey(generateIdempotencyKey());
    setShowModal(true);
  };

  const handleCloseModal = () => {
    if (checkingOut) {
      return;
    }
    setShowModal(false);
    setIdempotencyKey("");
    setCheckoutError("");
  };

  const handleConfirmCheckout = async () => {
    setCheckingOut(true);
    setCheckoutError("");
    const key = idempotencyKey || generateIdempotencyKey();
    if (!idempotencyKey) {
      setIdempotencyKey(key);
    }

    try {
      const response = await API.post(
        "/orders/checkout",
        {
          items: cartItems.map((item) => ({
            productId: item.id,
            quantity: item.quantity,
          })),
        },
        {
          headers: {
            "Idempotency-Key": key,
          },
        }
      );
      syncCartAfterCheckout();
      refreshData();
      setShowModal(false);
      setIdempotencyKey("");
      navigate("/orders", { state: { newOrder: response.data } });
    } catch (error) {
      setCheckoutError(formatProblemMessage(error, "Unable to complete checkout."));
    } finally {
      setCheckingOut(false);
    }
  };

  const activeAlert = checkoutError || cartError;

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

      {activeAlert && (
        <div className="alert alert-warning d-flex justify-content-between align-items-center mb-4" role="alert">
          <span>{activeAlert}</span>
          <button
            type="button"
            className="btn-close btn-sm"
            aria-label="Dismiss alert"
            onClick={() => {
              setCheckoutError("");
              clearCartError();
            }}
          ></button>
        </div>
      )}

      {cartItems.length === 0 ? (
        <div className="surface-card empty-state mx-auto" style={{ maxWidth: "520px" }}>
          <i className="bi bi-cart-x" aria-hidden="true"></i>
          <h2 className="h5 mb-2">Your cart is empty</h2>
          <p className="text-body-secondary mb-3">
            Looks like you haven&apos;t added anything yet.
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
                      {item.stockQuantity <= 5 && item.stockQuantity > 0 && (
                        <span className="ms-2 text-warning-emphasis">
                          · Only {item.stockQuantity} left
                        </span>
                      )}
                    </div>
                  </div>

                  <div className="qty-stepper">
                    <button
                      type="button"
                      aria-label={`Decrease quantity for ${item.name}`}
                      onClick={() => updateCartQuantity(item.id, item.quantity - 1)}
                      disabled={item.quantity <= 1}
                    >
                      <i className="bi bi-dash" aria-hidden="true"></i>
                    </button>
                    <span>{item.quantity}</span>
                    <button
                      type="button"
                      aria-label={`Increase quantity for ${item.name}`}
                      onClick={() => updateCartQuantity(item.id, item.quantity + 1)}
                      disabled={item.quantity >= item.stockQuantity}
                    >
                      <i className="bi bi-plus" aria-hidden="true"></i>
                    </button>
                  </div>

                  <div className="fw-bold text-end" style={{ minWidth: "90px" }}>
                    {formatPrice(Number(item.price) * item.quantity)}
                  </div>

                  <button
                    type="button"
                    className="btn btn-outline-danger btn-sm"
                    aria-label={`Remove ${item.name} from cart`}
                    onClick={() => removeFromCart(item.id)}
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
                onClick={handleOpenCheckout}
              >
                {isAuthenticated ? "Checkout" : "Sign in to Checkout"}
              </button>
              {!isAuthenticated && (
                <p className="small text-body-secondary text-center mt-2 mb-0">
                  Your bag will sync automatically when you sign in.
                </p>
              )}
            </div>
          </div>
        </div>
      )}

      <CheckoutPopup
        show={showModal}
        handleClose={handleCloseModal}
        cartItems={cartItems}
        totalPrice={totalPrice}
        handleCheckout={handleConfirmCheckout}
        checkingOut={checkingOut}
        errorMessage={checkoutError}
      />
    </div>
  );
};

export default Cart;
