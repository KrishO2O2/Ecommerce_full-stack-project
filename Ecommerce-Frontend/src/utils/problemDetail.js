export function formatProblemMessage(error, fallback) {
  const data = error?.response?.data;
  if (data?.errors && typeof data.errors === "object") {
    return Object.entries(data.errors)
      .map(([field, msg]) => `${field}: ${msg}`)
      .join(" | ");
  }
  return data?.detail || fallback;
}
