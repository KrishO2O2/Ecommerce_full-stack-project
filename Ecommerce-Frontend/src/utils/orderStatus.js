export const ORDER_STATUS_META = {
  PENDING: { label: "Pending", badgeClass: "text-bg-warning" },
  PAID: { label: "Paid", badgeClass: "text-bg-info" },
  SHIPPED: { label: "Shipped", badgeClass: "text-bg-primary" },
  DELIVERED: { label: "Delivered", badgeClass: "text-bg-success" },
  CANCELLED: { label: "Cancelled", badgeClass: "text-bg-secondary" },
};

const NEXT_STATUSES = {
  PENDING: ["PAID", "CANCELLED"],
  PAID: ["SHIPPED", "CANCELLED"],
  SHIPPED: ["DELIVERED"],
  DELIVERED: [],
  CANCELLED: [],
};

export const getOrderStatusMeta = (status) =>
  ORDER_STATUS_META[status] || { label: status || "Unknown", badgeClass: "text-bg-secondary" };

export const getNextAllowedStatuses = (status) => NEXT_STATUSES[status] || [];
