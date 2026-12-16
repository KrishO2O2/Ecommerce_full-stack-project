import { createContext, useCallback, useEffect, useState } from "react";
import API from "../axios";

const AppContext = createContext({
  data: [],
  pageInfo: { page: 0, size: 12, totalElements: 0, totalPages: 0, first: true, last: true },
  isError: "",
  cart: [],
  addToCart: (_product) => {},
  removeFromCart: (_productId) => {},
  refreshData: (_params) => {},
  clearCart: () => {},
});

export const AppProvider = ({ children }) => {
  const [data, setData] = useState([]);
  const [pageInfo, setPageInfo] = useState({
    page: 0,
    size: 12,
    totalElements: 0,
    totalPages: 0,
    first: true,
    last: true,
  });
  const [isError, setIsError] = useState("");
  const [cart, setCart] = useState(() => {
    try {
      return JSON.parse(localStorage.getItem("cart")) || [];
    } catch {
      return [];
    }
  });

  const addToCart = (product) => {
    setCart((prevCart) => {
      const existingProductIndex = prevCart.findIndex((item) => item.id === product.id);
      if (existingProductIndex !== -1) {
        return prevCart.map((item, index) =>
          index === existingProductIndex
            ? { ...item, quantity: item.quantity + 1 }
            : item
        );
      }
      return [...prevCart, { ...product, quantity: 1 }];
    });
  };

  const removeFromCart = (productId) => {
    setCart((prevCart) => prevCart.filter((item) => item.id !== productId));
  };

  const refreshData = useCallback(async (params = {}) => {
    try {
      setIsError("");
      const cleanParams = Object.fromEntries(
        Object.entries(params).filter(([, value]) => value !== undefined && value !== null && value !== "")
      );
      const response = await API.get("/products", { params: cleanParams });
      const payload = response.data;
      if (Array.isArray(payload)) {
        setData(payload);
      } else {
        setData(payload.content || []);
        setPageInfo({
          page: payload.page ?? 0,
          size: payload.size ?? 12,
          totalElements: payload.totalElements ?? 0,
          totalPages: payload.totalPages ?? 0,
          first: payload.first ?? true,
          last: payload.last ?? true,
        });
      }
    } catch (error) {
      setIsError(error.message);
    }
  }, []);

  const clearCart = () => {
    setCart([]);
  };

  useEffect(() => {
    localStorage.setItem("cart", JSON.stringify(cart));
  }, [cart]);

  return (
    <AppContext.Provider
      value={{
        data,
        pageInfo,
        isError,
        cart,
        addToCart,
        removeFromCart,
        refreshData,
        clearCart,
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

export default AppContext;
