import { useContext, useEffect, useRef, useState } from "react";
import { Link, NavLink, useNavigate } from "react-router-dom";
import AppContext from "../Context/Context";
import { useAuth } from "../hooks/useAuth";
import API from "../axios";
import unplugged from "../assets/unplugged.png";
import { formatPrice } from "../utils/currency";

const CATEGORIES = [
  "Laptop",
  "Headphone",
  "Mobile",
  "Electronics",
  "Toys",
  "Fashion",
];

const applyThemeToDocument = (themeName) => {
  const bsTheme = themeName === "dark-theme" ? "dark" : "light";
  document.documentElement.setAttribute("data-bs-theme", bsTheme);
  document.body.className = themeName;
  const meta = document.querySelector('meta[name="color-scheme"]');
  if (meta) {
    meta.setAttribute("content", bsTheme);
  }
};

const Navbar = ({ selectedCategory = "", onSelectCategory }) => {
  const getInitialTheme = () => {
    const storedTheme = localStorage.getItem("theme");
    if (storedTheme === "dark-theme" || storedTheme === "light-theme") {
      return storedTheme;
    }
    const prefersDark =
      window.matchMedia &&
      window.matchMedia("(prefers-color-scheme: dark)").matches;
    return prefersDark ? "dark-theme" : "light-theme";
  };

  const { cart } = useContext(AppContext);
  const { user, isAuthenticated, isAdmin, logout } = useAuth();
  const cartCount = cart.reduce((sum, item) => sum + item.quantity, 0);
  const navigate = useNavigate();

  const [theme, setTheme] = useState(getInitialTheme);
  const [input, setInput] = useState("");
  const [searchResults, setSearchResults] = useState([]);
  const [noResults, setNoResults] = useState(false);
  const [showSearchResults, setShowSearchResults] = useState(false);
  const searchWrapRef = useRef(null);

  useEffect(() => {
    applyThemeToDocument(theme);
  }, [theme]);

  useEffect(() => {
    const handleClickOutside = (event) => {
      if (searchWrapRef.current && !searchWrapRef.current.contains(event.target)) {
        setShowSearchResults(false);
      }
    };
    const handleKeyDown = (event) => {
      if (event.key === "Escape") {
        setShowSearchResults(false);
      }
    };
    document.addEventListener("mousedown", handleClickOutside);
    document.addEventListener("keydown", handleKeyDown);
    return () => {
      document.removeEventListener("mousedown", handleClickOutside);
      document.removeEventListener("keydown", handleKeyDown);
    };
  }, []);

  useEffect(() => {
    const trimmed = input.trim();
    if (!trimmed) {
      return;
    }

    const controller = new AbortController();
    const timerId = setTimeout(async () => {
      try {
        setShowSearchResults(true);
        const response = await API.get("/products", {
          params: { keyword: trimmed, size: 6 },
          signal: controller.signal,
        });
        const items = response.data?.content || [];
        setSearchResults(items);
        setNoResults(items.length === 0);
      } catch (error) {
        if (error.name !== "CanceledError" && error.code !== "ERR_CANCELED") {
          console.error("Error searching:", error);
        }
      }
    }, 220);

    return () => {
      clearTimeout(timerId);
      controller.abort();
    };
  }, [input]);

  const handleSearchInputChange = (value) => {
    setInput(value);
    if (!value.trim()) {
      setShowSearchResults(false);
      setSearchResults([]);
      setNoResults(false);
    }
  };

  const handleCategorySelect = (category) => {
    onSelectCategory(category);
    navigate("/");
  };

  const handleLogout = async () => {
    await logout();
    navigate("/");
  };

  const toggleTheme = () => {
    const newTheme = theme === "dark-theme" ? "light-theme" : "dark-theme";
    setTheme(newTheme);
    localStorage.setItem("theme", newTheme);
  };

  const isDark = theme === "dark-theme";

  return (
    <header className="sticky-top">
      <nav className="navbar navbar-expand-lg site-navbar py-2" aria-label="Primary">
        <div className="container">
          <Link
            className="site-brand me-4"
            to="/"
            onClick={() => onSelectCategory("")}
          >
            <span className="site-brand__icon" aria-hidden="true">
              <i className="bi bi-bag-check-fill"></i>
            </span>
            <span>ByteBazaar</span>
          </Link>

          <button
            className="navbar-toggler"
            type="button"
            data-bs-toggle="collapse"
            data-bs-target="#navbarSupportedContent"
            aria-controls="navbarSupportedContent"
            aria-expanded="false"
            aria-label="Toggle navigation"
          >
            <span className="navbar-toggler-icon"></span>
          </button>

          <div className="collapse navbar-collapse" id="navbarSupportedContent">
            <ul className="navbar-nav me-auto mb-2 mb-lg-0 gap-lg-1">
              <li className="nav-item">
                <NavLink
                  className="nav-link"
                  to="/"
                  end
                  onClick={() => onSelectCategory("")}
                >
                  Home
                </NavLink>
              </li>
              <li className="nav-item dropdown">
                <a
                  className="nav-link dropdown-toggle"
                  href="/"
                  role="button"
                  data-bs-toggle="dropdown"
                  aria-expanded="false"
                  onClick={(e) => e.preventDefault()}
                >
                  {selectedCategory ? `Category: ${selectedCategory}` : "Categories"}
                </a>
                <ul className="dropdown-menu">
                  <li>
                    <button
                      type="button"
                      className={`dropdown-item ${selectedCategory === "" ? "active" : ""}`}
                      onClick={() => handleCategorySelect("")}
                    >
                      All Categories
                    </button>
                  </li>
                  {CATEGORIES.map((category) => (
                    <li key={category}>
                      <button
                        type="button"
                        className={`dropdown-item ${selectedCategory === category ? "active" : ""}`}
                        onClick={() => handleCategorySelect(category)}
                      >
                        {category}
                      </button>
                    </li>
                  ))}
                </ul>
              </li>
              {isAuthenticated && (
                <li className="nav-item">
                  <NavLink className="nav-link" to="/orders">
                    Orders
                  </NavLink>
                </li>
              )}
              {isAdmin && (
                <li className="nav-item dropdown">
                  <a
                    className="nav-link dropdown-toggle"
                    href="#admin-menu"
                    role="button"
                    data-bs-toggle="dropdown"
                    aria-expanded="false"
                  >
                    Admin
                  </a>
                  <ul className="dropdown-menu">
                    <li>
                      <Link className="dropdown-item" to="/admin/products">
                        Manage Products
                      </Link>
                    </li>
                    <li>
                      <Link className="dropdown-item" to="/admin/orders">
                        Manage Orders
                      </Link>
                    </li>
                  </ul>
                </li>
              )}
            </ul>

            <div className="d-flex align-items-center gap-2 flex-wrap flex-lg-nowrap mt-2 mt-lg-0">
              <search ref={searchWrapRef} className="nav-search-wrap">
                <div className="input-group input-group-sm">
                  <span className="input-group-text">
                    <i className="bi bi-search" aria-hidden="true"></i>
                  </span>
                  <input
                    className="form-control"
                    type="search"
                    placeholder="Search products..."
                    aria-label="Search products"
                    value={input}
                    onFocus={() => {
                      if (input.trim()) setShowSearchResults(true);
                    }}
                    onChange={(e) => handleSearchInputChange(e.target.value)}
                  />
                </div>

                {showSearchResults && (
                  <div className="nav-search-dropdown" role="region" aria-label="Search results">
                    {searchResults.length > 0 ? (
                      searchResults.map((result) => (
                        <Link
                          key={result.id}
                          to={`/product/${result.id}`}
                          className="nav-search-item"
                          onClick={() => {
                            setShowSearchResults(false);
                            setInput("");
                          }}
                        >
                          <img
                            src={result.imageUrl || unplugged}
                            alt=""
                            className="nav-search-thumb"
                          />
                          <div className="flex-grow-1 min-w-0">
                            <div className="fw-semibold text-truncate small">
                              {result.name}
                            </div>
                            <div className="text-body-secondary small">
                              {result.brand} · {formatPrice(result.price)}
                            </div>
                          </div>
                        </Link>
                      ))
                    ) : (
                      noResults && (
                        <div className="p-3 text-center text-body-secondary small">
                          No products matching "{input.trim()}"
                        </div>
                      )
                    )}
                  </div>
                )}
              </search>

              <button
                type="button"
                className="theme-toggle-btn"
                onClick={toggleTheme}
                aria-label={isDark ? "Switch to light theme" : "Switch to dark theme"}
                title={isDark ? "Switch to light theme" : "Switch to dark theme"}
              >
                <i className={isDark ? "bi bi-moon-stars-fill" : "bi bi-sun-fill"} aria-hidden="true"></i>
              </button>

              <Link to="/cart" className="nav-cart-btn">
                <i className="bi bi-bag" aria-hidden="true"></i>
                <span>Cart</span>
                {cartCount > 0 && <span className="nav-cart-badge">{cartCount}</span>}
              </Link>

              {isAuthenticated ? (
                <div className="dropdown">
                  <button
                    type="button"
                    className="btn btn-outline-secondary btn-sm dropdown-toggle d-inline-flex align-items-center gap-2"
                    data-bs-toggle="dropdown"
                    aria-expanded="false"
                  >
                    <i className="bi bi-person-circle" aria-hidden="true"></i>
                    <span className="text-truncate" style={{ maxWidth: "120px" }}>
                      {user.fullName}
                    </span>
                    {isAdmin && <span className="badge text-bg-primary">Admin</span>}
                  </button>
                  <ul className="dropdown-menu dropdown-menu-end">
                    <li className="px-3 py-1 small text-body-secondary">
                      {user.email}
                    </li>
                    <li><hr className="dropdown-divider" /></li>
                    <li>
                      <Link className="dropdown-item" to="/orders">
                        My Orders
                      </Link>
                    </li>
                    {isAdmin && (
                      <>
                        <li>
                          <Link className="dropdown-item" to="/admin/products">
                            Manage Products
                          </Link>
                        </li>
                        <li>
                          <Link className="dropdown-item" to="/admin/orders">
                            Manage Orders
                          </Link>
                        </li>
                      </>
                    )}
                    <li>
                      <button
                        type="button"
                        className="dropdown-item text-danger"
                        onClick={handleLogout}
                      >
                        Sign out
                      </button>
                    </li>
                  </ul>
                </div>
              ) : (
                <div className="d-flex align-items-center gap-2">
                  <Link to="/login" className="btn btn-outline-primary btn-sm text-nowrap">
                    Sign in
                  </Link>
                  <Link to="/register" className="btn btn-primary btn-sm text-nowrap">
                    Register
                  </Link>
                </div>
              )}
            </div>
          </div>
        </div>
      </nav>
    </header>
  );
};

export default Navbar;
