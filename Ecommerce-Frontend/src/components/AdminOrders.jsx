import { useCallback, useEffect, useState } from "react";
import API from "../axios";
import { formatPrice } from "../utils/currency";
import { getNextAllowedStatuses, getOrderStatusMeta } from "../utils/orderStatus";
import { formatProblemMessage } from "../utils/problemDetail";

const STATUS_FILTERS = ["", "PENDING", "PAID", "SHIPPED", "DELIVERED", "CANCELLED"];

const AdminOrders = () => {
  const [statusFilter, setStatusFilter] = useState("");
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
  const [updatingId, setUpdatingId] = useState(null);

  const fetchOrders = useCallback(async (statusValue, pageNumber) => {
    const response = await API.get("/admin/orders", {
      params: {
        status: statusValue || undefined,
        page: pageNumber,
        size: 12,
      },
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
        const result = await fetchOrders(statusFilter, page);
        if (!cancelled) {
          setOrders(result.content);
          setPageInfo(result.pageInfo);
          setErrorMessage("");
        }
      } catch (error) {
        if (!cancelled) {
          setErrorMessage(formatProblemMessage(error, "Failed to load orders."));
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
  }, [fetchOrders, statusFilter, page]);

  const handleFilterChange = (nextStatus) => {
    setLoading(true);
    setErrorMessage("");
    setStatusFilter(nextStatus);
    setPage(0);
  };

  const goToPage = (nextPage) => {
    setLoading(true);
    setErrorMessage("");
    setPage(nextPage);
  };

  const handleTransition = async (orderId, nextStatus) => {
    setUpdatingId(orderId);
    setErrorMessage("");
    try {
      await API.patch(`/admin/orders/${orderId}/status`, { status: nextStatus });
      const result = await fetchOrders(statusFilter, page);
      setOrders(result.content);
      setPageInfo(result.pageInfo);
    } catch (error) {
      setErrorMessage(formatProblemMessage(error, "Unable to update order status."));
    } finally {
      setUpdatingId(null);
    }
  };

  return (
    <div className="container py-4">
      <div className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div>
          <h1 className="h3 fw-bold mb-1">Admin · Order Management</h1>
          <p className="text-body-secondary small mb-0">
            {pageInfo.totalElements} {pageInfo.totalElements === 1 ? "order" : "orders"}
            {statusFilter ? ` with status ${statusFilter}` : " across all customers"}
          </p>
        </div>

        <div className="d-flex flex-wrap gap-2" role="group" aria-label="Filter orders by status">
          {STATUS_FILTERS.map((status) => (
            <button
              key={status || "ALL"}
              type="button"
              className={`category-pill ${statusFilter === status ? "is-active" : ""}`}
              onClick={() => handleFilterChange(status)}
            >
              {status || "All"}
            </button>
          ))}
        </div>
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
              <span className="visually-hidden">Loading orders...</span>
            </div>
          </div>
        ) : orders.length === 0 ? (
          <div className="empty-state">
            <i className="bi bi-clipboard-check" aria-hidden="true"></i>
            <h2 className="h5 mb-2">No orders found</h2>
            <p className="text-body-secondary mb-0">
              {statusFilter ? `No ${statusFilter} orders match the filter.` : "Customer orders will appear here."}
            </p>
          </div>
        ) : (
          <div className="table-responsive">
            <table className="table align-middle mb-0">
              <thead>
                <tr>
                  <th scope="col">Order</th>
                  <th scope="col">Customer</th>
                  <th scope="col">Items</th>
                  <th scope="col">Total</th>
                  <th scope="col">Placed</th>
                  <th scope="col">Status</th>
                  <th scope="col" className="text-end">Transition</th>
                </tr>
              </thead>
              <tbody>
                {orders.map((order) => {
                  const meta = getOrderStatusMeta(order.status);
                  const nextStatuses = getNextAllowedStatuses(order.status);
                  return (
                    <tr key={order.id}>
                      <td className="fw-semibold">#{order.id}</td>
                      <td>
                        <div className="fw-semibold">{order.customerName}</div>
                        <div className="small text-body-secondary">{order.customerEmail}</div>
                      </td>
                      <td>
                        <div className="small">
                          {order.totalItems} {order.totalItems === 1 ? "item" : "items"}
                        </div>
                        <div className="small text-body-secondary text-truncate" style={{ maxWidth: "240px" }}>
                          {order.items.map((i) => `${i.productName} ×${i.quantity}`).join(", ")}
                        </div>
                      </td>
                      <td className="fw-semibold text-nowrap">{formatPrice(order.totalAmount)}</td>
                      <td className="small text-body-secondary text-nowrap">
                        {new Date(order.createdAt).toLocaleString("en-IN")}
                      </td>
                      <td>
                        <span className={`badge ${meta.badgeClass}`}>{meta.label}</span>
                      </td>
                      <td className="text-end">
                        {nextStatuses.length === 0 ? (
                          <span className="small text-body-secondary">Terminal</span>
                        ) : (
                          <div className="d-inline-flex gap-2 justify-content-end flex-wrap">
                            {nextStatuses.map((next) => (
                              <button
                                key={next}
                                type="button"
                                className={`btn btn-sm ${
                                  next === "CANCELLED" ? "btn-outline-danger" : "btn-outline-primary"
                                }`}
                                disabled={updatingId === order.id}
                                onClick={() => handleTransition(order.id, next)}
                              >
                                {next === "CANCELLED" ? "Cancel" : `Mark ${next.charAt(0) + next.slice(1).toLowerCase()}`}
                              </button>
                            ))}
                          </div>
                        )}
                      </td>
                    </tr>
                  );
                })}
              </tbody>
            </table>
          </div>
        )}
      </div>

      {pageInfo.totalPages > 1 && (
        <nav
          aria-label="Admin orders pagination"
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

export default AdminOrders;
