import { createContext, useCallback, useEffect, useRef, useState } from "react";
import API from "../axios";
import { useAuth } from "../hooks/useAuth";
import { formatProblemMessage } from "../utils/problemDetail";

const GUEST_CART_KEY = "cart";

const readGuestCart = () => {
  try {
    const parsed = JSON.parse(localStorage.getItem(GUEST_CART_KEY));
    return Array.isArray(parsed) ? parsed : [];
  } catch {
    return [];
  }
};

const writeGuestCart = (items) => {
  if (!items || items.length === 0) {
    localStorage.removeItem(GUEST_CART_KEY);
  } else {
    localStorage.setItem(GUEST_CART_KEY, JSON.stringify(items));
  }
};

const mapServerCartItem = (item) => ({
  id: item.productId,
  name: item.name,
  brand: item.brand,
  price: Number(item.unitPrice),
  quantity: item.quantity,
  lineTotal: Number(item.lineTotal),
  stockQuantity: item.stockQuantity,
  productAvailable: item.productAvailable,
  imageUrl: item.imageUrl,
});

const AppContext = createContext({
  data: [],
  pageInfo: { page: 0, size: 12, totalElements: 0, totalPages: 0, first: true, last: true },
  isError: "",
  cart: [],
  cartError: "",
  clearCartError: () => {},
  addToCart: async (_product) => false,
  updateCartQuantity: async (_productId, _quantity) => false,
  removeFromCart: async (_productId) => {},
  refreshData: async (_params) => {},
  refreshCart: async () => {},
  clearCart: async () => {},
  syncCartAfterCheckout: () => {},
});

export const AppProvider = ({ children }) => {
  const { user, isAuthenticated, isLoading: authLoading } = useAuth();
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
  const [guestCart, setGuestCart] = useState(readGuestCart);
  const [serverCartState, setServerCartState] = useState({ userId: null, items: [] });
  const [cartError, setCartError] = useState("");
  const lastMergedUserIdRef = useRef(null);

  const activeUserId = user?.id ?? null;
  const cart = isAuthenticated
    ? (serverCartState.userId === activeUserId ? serverCartState.items : [])
    : guestCart;

  const clearCartError = useCallback(() => {
    setCartError("");
  }, []);

  const hydrateOrMergeServerCart = useCallback(async (userId) => {
    const pendingGuest = readGuestCart()
      .filter((item) => item?.id && Number(item.quantity) > 0)
      .map((item) => ({ productId: item.id, quantity: Number(item.quantity) }));

    let response;
    if (pendingGuest.length > 0) {
      response = await API.post("/cart/merge", { items: pendingGuest });
      localStorage.removeItem(GUEST_CART_KEY);
      setGuestCart([]);
    } else {
      response = await API.get("/cart");
    }

    const mapped = (response.data?.items || []).map(mapServerCartItem);
    setServerCartState({ userId, items: mapped });
    setCartError("");
  }, []);

  useEffect(() => {
    if (authLoading) {
      return;
    }
    if (!isAuthenticated || !activeUserId) {
      lastMergedUserIdRef.current = null;
      return;
    }
    if (lastMergedUserIdRef.current === activeUserId) {
      return;
    }

    let cancelled = false;
    (async () => {
      try {
        await hydrateOrMergeServerCart(activeUserId);
        if (!cancelled) {
          lastMergedUserIdRef.current = activeUserId;
        }
      } catch (error) {
        if (!cancelled) {
          setCartError(formatProblemMessage(error, "Unable to sync your shopping cart."));
        }
      }
    })();

    return () => {
      cancelled = true;
    };
  }, [authLoading, isAuthenticated, activeUserId, hydrateOrMergeServerCart]);

  const refreshCart = useCallback(async () => {
    if (!isAuthenticated || !activeUserId) {
      return;
    }
    try {
      const response = await API.get("/cart");
      setServerCartState({
        userId: activeUserId,
        items: (response.data?.items || []).map(mapServerCartItem),
      });
      setCartError("");
    } catch (error) {
      setCartError(formatProblemMessage(error, "Failed to load your shopping cart."));
    }
  }, [isAuthenticated, activeUserId]);

  const addToCart = useCallback(
    async (product) => {
      setCartError("");
      if (isAuthenticated && activeUserId) {
        try {
          const response = await API.post("/cart/items", {
            productId: product.id,
            quantity: 1,
          });
          setServerCartState({
            userId: activeUserId,
            items: (response.data?.items || []).map(mapServerCartItem),
          });
          return true;
        } catch (error) {
          setCartError(formatProblemMessage(error, "Could not add item to cart."));
          return false;
        }
      }

      let added = true;
      setGuestCart((prevCart) => {
        const idx = prevCart.findIndex((item) => item.id === product.id);
        const currentQty = idx !== -1 ? prevCart[idx].quantity : 0;
        const maxStock = product.stockQuantity ?? 0;
        if (!product.productAvailable || currentQty + 1 > maxStock) {
          added = false;
          setCartError(`Only ${maxStock} unit(s) available for '${product.name}'.`);
          return prevCart;
        }
        const next =
          idx !== -1
            ? prevCart.map((item, i) => (i === idx ? { ...item, quantity: item.quantity + 1 } : item))
            : [...prevCart, { ...product, quantity: 1 }];
        writeGuestCart(next);
        return next;
      });
      return added;
    },
    [isAuthenticated, activeUserId]
  );

  const updateCartQuantity = useCallback(
    async (productId, nextQuantity) => {
      const targetQty = Math.max(1, Number(nextQuantity) || 1);
      setCartError("");
      if (isAuthenticated && activeUserId) {
        try {
          const response = await API.patch(`/cart/items/${productId}`, { quantity: targetQty });
          setServerCartState({
            userId: activeUserId,
            items: (response.data?.items || []).map(mapServerCartItem),
          });
          return true;
        } catch (error) {
          setCartError(formatProblemMessage(error, "Unable to update quantity."));
          return false;
        }
      }

      let updated = true;
      setGuestCart((prevCart) => {
        const next = prevCart.map((item) => {
          if (item.id !== productId) {
            return item;
          }
          const maxStock = item.stockQuantity ?? targetQty;
          if (targetQty > maxStock) {
            updated = false;
            setCartError(`Only ${maxStock} unit(s) available for '${item.name}'.`);
            return item;
          }
          return { ...item, quantity: targetQty };
        });
        writeGuestCart(next);
        return next;
      });
      return updated;
    },
    [isAuthenticated, activeUserId]
  );

  const removeFromCart = useCallback(
    async (productId) => {
      setCartError("");
      if (isAuthenticated && activeUserId) {
        try {
          const response = await API.delete(`/cart/items/${productId}`);
          setServerCartState({
            userId: activeUserId,
            items: (response.data?.items || []).map(mapServerCartItem),
          });
        } catch (error) {
          setCartError(formatProblemMessage(error, "Failed to remove item from cart."));
        }
        return;
      }

      setGuestCart((prevCart) => {
        const next = prevCart.filter((item) => item.id !== productId);
        writeGuestCart(next);
        return next;
      });
    },
    [isAuthenticated, activeUserId]
  );

  const clearCart = useCallback(async () => {
    setCartError("");
    if (isAuthenticated && activeUserId) {
      try {
        await API.delete("/cart");
        setServerCartState({ userId: activeUserId, items: [] });
      } catch (error) {
        setCartError(formatProblemMessage(error, "Failed to clear cart."));
      }
      return;
    }

    setGuestCart([]);
    writeGuestCart([]);
  }, [isAuthenticated, activeUserId]);

  const syncCartAfterCheckout = useCallback(() => {
    if (isAuthenticated && activeUserId) {
      setServerCartState({ userId: activeUserId, items: [] });
    }
    setGuestCart([]);
    writeGuestCart([]);
    setCartError("");
  }, [isAuthenticated, activeUserId]);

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

  return (
    <AppContext.Provider
      value={{
        data,
        pageInfo,
        isError,
        cart,
        cartError,
        clearCartError,
        addToCart,
        updateCartQuantity,
        removeFromCart,
        refreshData,
        refreshCart,
        clearCart,
        syncCartAfterCheckout,
      }}
    >
      {children}
    </AppContext.Provider>
  );
};

export default AppContext;
