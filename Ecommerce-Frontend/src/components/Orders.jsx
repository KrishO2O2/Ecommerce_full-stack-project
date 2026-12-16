import { useCallback, useContext, useEffect, useState } from "react";
import { Link, useLocation } from "react-router-dom";
import API from "../axios";
import AppContext from "../Context/Context";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";
import { getOrderStatusMeta } from "../utils/orderStatus";
import { formatProblemMessage } from "../utils/problemDetail";

const Orders = () => {
  const location = useLocation();
  const { refreshData } = useContext(AppContext);
  const [placedOrderBanner, setPlacedOrderBanner] = useState(location.state?.newOrder || null);

  const [orders, setOrders] = useState([]);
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
  const [cancellingId, setCancellingId] = useState(null);

  const fetchOrders = useCallback(async (pageNumber) => {
    const response = await API.get("/orders", {
      params: { page: pageNumber, size: 8 },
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
        const result = await fetchOrders(page);
        if (!cancelled) {
          setOrders(result.content);
          setPageInfo(result.pageInfo);
          setErrorMessage("");
        }
      } catch (error) {
        if (!cancelled) {
          setErrorMessage(formatProblemMessage(error, "Failed to load your order history."));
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
  }, [fetchOrders, page]);

  const goToPage = (nextPage) => {
    setLoading(true);
    setErrorMessage("");
    setPage(nextPage);
  };

  const handleCancelOrder = async (orderId) => {
    if (!window.confirm(`Cancel Order #${orderId} and restore product stock?`)) {
      return;
    }
    setCancellingId(orderId);
    setErrorMessage("");
    try {
      await API.post(`/orders/${orderId}/cancel`);
      const result = await fetchOrders(page);
      setOrders(result.content);
      setPageInfo(result.pageInfo);
      refreshData();
    } catch (error) {
      setErrorMessage(formatProblemMessage(error, "Unable to cancel order."));
    } finally {
      setCancellingId(null);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h1 className="h3 fw-bold mb-1">My Orders</h1>
          <p className="text-body-secondary small mb-0">
            {pageInfo.totalElements} {pageInfo.totalElements === 1 ? "order" : "orders"} placed
          </p>
        </div>
        <Link to="/" className="btn btn-outline-primary btn-sm">
          Continue shopping
        </Link>
      </div>

      {placedOrderBanner && (
        <div
          className="alert alert-success d-flex justify-content-between align-items-center mb-4"
          role="status"
        >
          <span>
            Order <strong>#{placedOrderBanner.id}</strong> placed for{" "}
            <strong>{formatPrice(placedOrderBanner.totalAmount)}</strong>. Stock has been reserved.
          </span>
          <button
            type="button"
            className="btn-close btn-sm"
            aria-label="Dismiss confirmation"
            onClick={() => setPlacedOrderBanner(null)}
          ></button>
        </div>
      )}

      {errorMessage && (
        <div className="alert alert-danger" role="alert" aria-live="polite">
          {errorMessage}
        </div>
      )}

      {loading ? (
        <div className="surface-card p-5 text-center">
          <div className="spinner-border text-primary" role="status">
            <span className="visually-hidden">Loading orders...</span>
          </div>
        </div>
      ) : orders.length === 0 ? (
        <div className="surface-card empty-state mx-auto" style={{ maxWidth: "520px" }}>
          <i className="bi bi-receipt" aria-hidden="true"></i>
          <h2 className="h5 mb-2">No orders yet</h2>
          <p className="text-body-secondary mb-3">
            When you place an order, it will appear here with itemized price snapshots.
          </p>
          <Link to="/" className="btn btn-primary px-4">
            Browse Products
          </Link>
        </div>
      ) : (
        <div className="d-flex flex-column gap-3">
          {orders.map((order) => {
            const statusMeta = getOrderStatusMeta(order.status);
            return (
              <section key={order.id} className="surface-card p-3 p-md-4">
                <div className="d-flex flex-wrap justify-content-between align-items-center gap-2 pb-3 border-bottom">
                  <div className="d-flex flex-wrap align-items-center gap-3">
                    <span className="fw-bold">Order #{order.id}</span>
                    <span className={`badge ${statusMeta.badgeClass}`}>{statusMeta.label}</span>
                    <span className="small text-body-secondary">
                      {new Date(order.createdAt).toLocaleString("en-IN")}
                    </span>
                  </div>
                  <div className="d-flex align-items-center gap-3">
                    <span className="fw-bold fs-5">{formatPrice(order.totalAmount)}</span>
                    {order.status === "PENDING" && (
                      <button
                        type="button"
                        className="btn btn-outline-danger btn-sm"
                        disabled={cancellingId === order.id}
                        onClick={() => handleCancelOrder(order.id)}
                      >
                        {cancellingId === order.id ? "Cancelling..." : "Cancel Order"}
                      </button>
                    )}
                  </div>
                </div>

                <div className="pt-3 d-flex flex-column gap-2">
                  {order.items.map((item) => (
                    <div
                      key={`${order.id}-${item.productId}`}
                      className="d-flex align-items-center gap-3"
                    >
                      <Link to={`/product/${item.productId}`}>
                        <img
                          src={item.imageUrl || unplugged}
                          alt={item.productName}
                          className="nav-search-thumb"
                        />
                      </Link>
                      <div className="flex-grow-1 min-w-0">
                        <Link
                          to={`/product/${item.productId}`}
                          className="fw-semibold text-decoration-none text-reset text-truncate d-block"
                        >
                          {item.productName}
                        </Link>
                        <div className="small text-body-secondary">
                          {item.productBrand} · Qty {item.quantity} × {formatPrice(item.unitPrice)}
                        </div>
                      </div>
                      <div className="fw-semibold text-nowrap">
                        {formatPrice(item.lineTotal)}
                      </div>
                    </div>
                  ))}
                </div>
              </section>
            );
          })}
        </div>
      )}

      {pageInfo.totalPages > 1 && (
        <nav
          aria-label="Order history pagination"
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

export default Orders;
