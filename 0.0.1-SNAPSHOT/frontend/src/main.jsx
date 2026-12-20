import React, { useEffect, useRef, useState } from "react";
import { createRoot } from "react-dom/client";
import "bootstrap/dist/css/bootstrap.min.css";
import "./style.css";

const categories = ["TOOLS", "OFFICE", "ELECTRONICS"];

function App() {
  const [session, setSession] = useState(null);
  const [credentials, setCredentials] = useState({ username: "", password: "" });
  const [loginError, setLoginError] = useState("");
  const [loginLoading, setLoginLoading] = useState(false);
  const [query, setQuery] = useState("");
  const [category, setCategory] = useState("");
  const [page, setPage] = useState(0);
  const [result, setResult] = useState(null);
  const [loading, setLoading] = useState(false);
  const [error, setError] = useState("");
  const [refresh, setRefresh] = useState(0);
  const generation = useRef(0);
  const controller = useRef(null);

  function clearSession(message = "") {
    controller.current?.abort();
    setSession(null);
    setResult(null);
    setError(message);
    setLoginError("");
    setCredentials({ username: "", password: "" });
  }

  async function login(event) {
    event.preventDefault();
    setLoginError("");
    setLoginLoading(true);
    try {
      const response = await fetch("/api/auth/login", {
        method: "POST",
        headers: { "Content-Type": "application/json" },
        body: JSON.stringify(credentials),
      });
      if (!response.ok) {
        throw new Error(response.status === 401 ? "Invalid username or password." : "Sign-in failed. Please try again.");
      }
      const data = await response.json();
      setSession({ token: data.accessToken, role: data.role });
      setCredentials({ username: "", password: "" });
      setPage(0);
      setQuery("");
      setCategory("");
      setError("");
    } catch (requestError) {
      setLoginError(requestError.message || "Unable to sign in.");
    } finally {
      setLoginLoading(false);
    }
  }

  function changeFilters(update) {
    generation.current += 1;
    controller.current?.abort();
    setLoading(true);
    setError("");
    update();
  }

  useEffect(() => {
    if (!session) return undefined;
    const requestId = generation.current;
    const requestController = new AbortController();
    controller.current = requestController;
    const timer = window.setTimeout(async () => {
      setLoading(true);
      setError("");
      const params = new URLSearchParams({ q: query, page: String(page), size: "20" });
      if (category) params.set("category", category);
      try {
        const response = await fetch(`/api/products/search?${params}`, {
          headers: { Authorization: `Bearer ${session.token}` },
          signal: requestController.signal,
        });
        if (response.status === 401) {
          if (requestId === generation.current) clearSession("Your session expired. Please sign in again.");
          return;
        }
        if (!response.ok) {
          throw new Error(response.status === 403 ? "You are not allowed to search the catalog." : "Search failed. Please try again.");
        }
        const data = await response.json();
        if (requestId === generation.current) setResult(data);
      } catch (requestError) {
        if (requestError.name !== "AbortError" && requestId === generation.current) {
          setError(requestError.message || "Search failed. Please try again.");
        }
      } finally {
        if (requestId === generation.current) setLoading(false);
      }
    }, 300);
    return () => {
      window.clearTimeout(timer);
      requestController.abort();
    };
  }, [session, query, category, page, refresh]);

  async function hideProduct(productId) {
    setError("");
    try {
      const response = await fetch(`/api/products/${encodeURIComponent(productId)}/visibility`, {
        method: "PATCH",
        headers: {
          Authorization: `Bearer ${session.token}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({ active: false }),
      });
      if (response.status === 401) {
        clearSession("Your session expired. Please sign in again.");
        return;
      }
      if (!response.ok) {
        throw new Error(response.status === 403 ? "Only admins can hide products." : "Unable to hide this product.");
      }
      setRefresh((value) => value + 1);
    } catch (requestError) {
      setError(requestError.message || "Unable to hide this product.");
    }
  }

  if (!session) {
    return (
      <main className="auth-page container">
        <section className="auth-card card border-0 shadow-sm" aria-labelledby="signin-title">
          <div className="card-body p-4 p-md-5">
            <div className="brand-mark" aria-hidden="true">S</div>
            <p className="eyebrow mb-2">INTERNAL CATALOG</p>
            <h1 className="h3 mb-2" id="signin-title">Sign in to SearchHub</h1>
            <p className="text-secondary mb-4">Use your team account to search the inventory.</p>
            {error && <div role="alert" className="alert alert-warning">{error}</div>}
            {loginError && <div role="alert" className="alert alert-danger">{loginError}</div>}
            <form onSubmit={login}>
              <div className="mb-3">
                <label htmlFor="username" className="form-label">Username</label>
                <input
                  id="username"
                  className="form-control form-control-lg"
                  autoComplete="username"
                  value={credentials.username}
                  onChange={(event) => setCredentials({ ...credentials, username: event.target.value })}
                  required
                />
              </div>
              <div className="mb-4">
                <label htmlFor="password" className="form-label">Password</label>
                <input
                  id="password"
                  type="password"
                  className="form-control form-control-lg"
                  autoComplete="current-password"
                  value={credentials.password}
                  onChange={(event) => setCredentials({ ...credentials, password: event.target.value })}
                  required
                />
              </div>
              <button className="btn btn-primary btn-lg w-100" type="submit" disabled={loginLoading}>
                {loginLoading ? "Signing in…" : "Sign in"}
              </button>
            </form>
          </div>
        </section>
      </main>
    );
  }

  return (
    <main className="app-shell container py-4 py-lg-5">
      <header className="d-flex flex-wrap justify-content-between align-items-center gap-3 mb-4">
        <div className="d-flex align-items-center gap-3">
          <div className="brand-mark small-mark" aria-hidden="true">S</div>
          <div>
            <p className="eyebrow mb-1">INVENTORY SEARCH</p>
            <h1 className="h3 mb-0">SearchHub Catalog</h1>
          </div>
        </div>
        <div className="d-flex align-items-center gap-3">
          <span className="badge text-bg-light border">{session.role}</span>
          <button className="btn btn-outline-secondary" onClick={() => clearSession()} type="button">Sign out</button>
        </div>
      </header>

      <section className="card border-0 shadow-sm mb-4" aria-label="Catalog search">
        <div className="card-body p-3 p-md-4">
          <div className="row g-3 align-items-end">
            <div className="col-12 col-md-8">
              <label htmlFor="search-name" className="form-label">Product name starts with</label>
              <input
                id="search-name"
                className="form-control"
                placeholder="Try “alpha”"
                value={query}
                maxLength={80}
                onChange={(event) => changeFilters(() => { setQuery(event.target.value); setPage(0); })}
              />
            </div>
            <div className="col-12 col-md-4">
              <label htmlFor="category" className="form-label">Category</label>
              <select
                id="category"
                className="form-select"
                value={category}
                onChange={(event) => changeFilters(() => { setCategory(event.target.value); setPage(0); })}
              >
                <option value="">All categories</option>
                {categories.map((option) => <option key={option} value={option}>{option}</option>)}
              </select>
            </div>
          </div>
        </div>
      </section>

      <section className="card border-0 shadow-sm" aria-labelledby="results-title">
        <div className="card-header bg-white border-0 px-3 px-md-4 pt-4 pb-2 d-flex flex-wrap justify-content-between align-items-center gap-2">
          <div>
            <h2 className="h5 mb-1" id="results-title">Products</h2>
            <p className="text-secondary small mb-0" aria-live="polite">
              {loading ? "Searching catalog…" : result ? `${result.total.toLocaleString()} matching products` : "Search results"}
            </p>
          </div>
        </div>
        <div className="card-body p-0">
          {error && <div role="alert" className="alert alert-danger mx-3 mx-md-4 mt-2">{error}</div>}
          {loading && <div className="loading-bar" role="status"><span className="visually-hidden">Loading results</span></div>}
          {!loading && result?.items.length === 0 && !error && (
            <div className="empty-state text-center px-4 py-5">
              <h3 className="h6">No products found</h3>
              <p className="text-secondary mb-0">Try a different name or category.</p>
            </div>
          )}
          {result?.items.length > 0 && (
            <div className="table-responsive">
              <table className="table align-middle mb-0">
                <thead><tr><th scope="col">Product</th><th scope="col">Category</th><th scope="col">Price</th>{session.role === "ADMIN" && <th scope="col"><span className="visually-hidden">Actions</span></th>}</tr></thead>
                <tbody>
                  {result.items.map((item) => (
                    <tr key={item.id}>
                      <td><span className="product-name">{item.name}</span><span className="product-id d-block">{item.id}</span></td>
                      <td><span className="category-chip">{item.category}</span></td>
                      <td>{new Intl.NumberFormat("en-US", { style: "currency", currency: "USD" }).format(item.priceCents / 100)}</td>
                      {session.role === "ADMIN" && <td className="text-end"><button className="btn btn-sm btn-outline-danger" onClick={() => hideProduct(item.id)} type="button">Hide</button></td>}
                    </tr>
                  ))}
                </tbody>
              </table>
            </div>
          )}
        </div>
        <footer className="card-footer bg-white border-0 px-3 px-md-4 py-3 d-flex justify-content-between align-items-center">
          <span className="small text-secondary">
            {result ? `Page ${result.page + 1} of ${Math.max(result.totalPages, 1)}` : " "}
          </span>
          <div className="btn-group" aria-label="Search result pages">
            <button className="btn btn-outline-secondary" type="button" onClick={() => changeFilters(() => setPage((value) => Math.max(0, value - 1)))} disabled={page === 0 || loading}>Previous</button>
            <button className="btn btn-outline-secondary" type="button" onClick={() => changeFilters(() => setPage((value) => value + 1))} disabled={!result || page + 1 >= result.totalPages || loading}>Next</button>
          </div>
        </footer>
      </section>
    </main>
  );
}

createRoot(document.getElementById("root")).render(<App />);
