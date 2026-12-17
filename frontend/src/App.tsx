import { useEffect, useState, type FormEvent, type ReactNode } from "react";
import {
  Link,
  Navigate,
  NavLink,
  Route,
  Routes,
  useNavigate,
  useParams,
} from "react-router-dom";
import {
  Activity,
  ArrowDown,
  ArrowUp,
  ArrowUpRight,
  BriefcaseBusiness,
  Building2,
  Check,
  ChevronDown,
  CircleHelp,
  ContactRound,
  FileUp,
  LayoutDashboard,
  LogOut,
  Plus,
  Search,
  Settings2,
  Sparkles,
  Users,
  X,
} from "lucide-react";
import { api, request } from "./api";
import { useAuth } from "./auth";
import type {
  Account,
  CrmObject,
  CustomFieldDefinition,
  ImportJob,
  Lead,
  Opportunity,
  User,
} from "./types";

const nav = [
  { to: "/", label: "Overview", icon: LayoutDashboard },
  { to: "/opportunities", label: "Opportunities", icon: BriefcaseBusiness },
  { to: "/accounts", label: "Accounts", icon: Building2 },
  { to: "/contacts", label: "Contacts", icon: ContactRound },
  { to: "/leads", label: "Leads", icon: Users },
  { to: "/imports", label: "Imports", icon: FileUp },
  { to: "/settings/custom-fields", label: "Custom fields", icon: Settings2 },
];

function App() {
  const { user, ready } = useAuth();
  if (!ready)
    return (
      <div className="boot-screen">
        <div className="brand-mark">t</div>
        <span>Opening your workspace…</span>
      </div>
    );
  return (
    <Routes>
      <Route
        path="/login"
        element={user ? <Navigate to="/" replace /> : <LoginPage />}
      />
      <Route
        path="/*"
        element={
          user ? <Workspace user={user} /> : <Navigate to="/login" replace />
        }
      />
    </Routes>
  );
}

function LoginPage() {
  const { login } = useAuth();
  const navigate = useNavigate();
  const [tenant, setTenant] = useState("");
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  async function submit(event: FormEvent) {
    event.preventDefault();
    setError("");
    setBusy(true);
    try {
      await login(tenant.trim(), email.trim(), password);
      navigate("/", { replace: true });
    } catch (e) {
      setError(e instanceof Error ? e.message : "Sign in failed");
    } finally {
      setBusy(false);
    }
  }
  return (
    <main className="login-shell">
      <div className="login-decoration">
        <div className="brand">
          <span className="brand-mark">t</span>
          <span>tenantly</span>
        </div>
        <div className="login-message">
          <div className="eyebrow">A clearer view of every relationship</div>
          <h1>
            Build customer
            <br />
            <em>momentum.</em>
          </h1>
          <p>
            Your team’s accounts, conversations, and opportunities, all in one
            place.
          </p>
          <div className="login-art">
            <div className="art-line line-one" />
            <div className="art-line line-two" />
            <div className="art-card art-card-a">
              <span className="art-dot" />
              <b>Northstar Labs</b>
              <small>Opportunity · $48,000</small>
            </div>
            <div className="art-card art-card-b">
              <span className="art-avatar">JM</span>
              <b>Jordan Miller</b>
              <small>New lead · just now</small>
            </div>
            <span className="art-orb orb-one" />
            <span className="art-orb orb-two" />
          </div>
        </div>
        <small className="login-foot">
          A focused CRM for teams that move together.
        </small>
      </div>
      <div className="login-panel">
        <form className="login-form" onSubmit={submit}>
          <div className="eyebrow">Welcome back</div>
          <h2>Sign in to Tenantly</h2>
          <p className="muted">Enter your workspace details to continue.</p>
          <label>
            Workspace slug
            <input
              autoComplete="organization"
              required
              value={tenant}
              onChange={(e) => setTenant(e.target.value)}
              placeholder="acme-inc"
            />
          </label>
          <label>
            Email address
            <input
              type="email"
              autoComplete="username"
              required
              value={email}
              onChange={(e) => setEmail(e.target.value)}
              placeholder="you@company.com"
            />
          </label>
          <label>
            Password
            <input
              type="password"
              autoComplete="current-password"
              required
              value={password}
              onChange={(e) => setPassword(e.target.value)}
              placeholder="Enter your password"
            />
          </label>
          {error && (
            <div className="form-error" role="alert">
              {error}
            </div>
          )}
          <button className="button primary full" disabled={busy}>
            {busy ? "Signing in…" : "Sign in"}
            <ArrowUpRight size={16} />
          </button>
          <div className="login-note">
            <CircleHelp size={15} /> Your workspace administrator can help with
            account access.
          </div>
        </form>
      </div>
    </main>
  );
}

function Workspace({ user }: { user: User }) {
  const { logout } = useAuth();
  const [menu, setMenu] = useState(false);
  return (
    <div className="app-shell">
      <aside className="sidebar">
        <Link to="/" className="brand">
          <span className="brand-mark">t</span>
          <span>tenantly</span>
        </Link>
        <div className="workspace-switch">
          <div className="workspace-icon">
            {user.tenantSlug.slice(0, 1).toUpperCase()}
          </div>
          <div className="workspace-name">
            <b>{title(user.tenantSlug)}</b>
            <small>{user.planTier} workspace</small>
          </div>
          <ChevronDown size={15} />
        </div>
        <div className="nav-label">WORKSPACE</div>
        <nav>
          {nav.map((item) => (
            <NavLink
              key={item.to}
              end={item.to === "/"}
              to={item.to}
              className={({ isActive }) =>
                `nav-link${isActive ? " active" : ""}`
              }
            >
              <item.icon size={17} />
              <span>{item.label}</span>
              {item.to === "/leads" && <span className="nav-count">12</span>}
            </NavLink>
          ))}
        </nav>
        <div className="sidebar-bottom">
          <div className="help-card">
            <span className="help-icon">
              <Sparkles size={15} />
            </span>
            <b>Getting started</b>
            <p>Make Tenantly work for the way your team sells.</p>
            <button className="text-button">
              Explore tips <ArrowUpRight size={13} />
            </button>
          </div>
          <div className="profile-wrap">
            <button className="profile" onClick={() => setMenu((v) => !v)}>
              <span className="avatar">{initials(user.fullName)}</span>
              <span className="profile-copy">
                <b>{user.fullName}</b>
                <small>{user.role.replaceAll("_", " ").toLowerCase()}</small>
              </span>
              <ChevronDown size={15} />
            </button>
            {menu && (
              <button className="logout-menu" onClick={() => void logout()}>
                <LogOut size={15} /> Sign out
              </button>
            )}
          </div>
        </div>
      </aside>
      <main className="main-area">
        <header className="topbar">
          <div className="breadcrumbs">
            <span>Workspace</span>
            <span className="crumb-slash">/</span>
            <b>
              {title(
                location.pathname.split("/").filter(Boolean).at(-1) ??
                  "overview",
              ).replace("Custom-fields", "Custom fields")}
            </b>
          </div>
          <div className="top-actions">
            <span className="top-date">
              {new Intl.DateTimeFormat("en", {
                weekday: "short",
                month: "short",
                day: "numeric",
              }).format(new Date())}
            </span>
            <button className="icon-button" aria-label="Help">
              <CircleHelp size={18} />
            </button>
            <button className="top-avatar" aria-label="Profile">
              {initials(user.fullName)}
            </button>
          </div>
        </header>
        <Routes>
          <Route index element={<OverviewPage />} />
          <Route path="opportunities" element={<PipelinePage />} />
          <Route
            path="opportunities/new"
            element={<CreateRecordPage resource="opportunities" />}
          />
          <Route
            path="accounts"
            element={<RecordsPage resource="accounts" />}
          />
          <Route
            path="contacts"
            element={<RecordsPage resource="contacts" />}
          />
          <Route path="leads" element={<RecordsPage resource="leads" />} />
          <Route path=":resource/new" element={<CreateRecordPage />} />
          <Route path=":resource/:id" element={<RecordDetailPage />} />
          <Route path="imports" element={<ImportsPage />} />
          <Route path="settings/custom-fields" element={<CustomFieldsPage />} />
          <Route path="*" element={<Navigate to="/" replace />} />
        </Routes>
      </main>
    </div>
  );
}

function PageHeader({
  eyebrow,
  title: heading,
  description,
  action,
}: {
  eyebrow: string;
  title: string;
  description?: string;
  action?: ReactNode;
}) {
  return (
    <div className="page-heading">
      <div>
        <div className="eyebrow">{eyebrow}</div>
        <h1>{heading}</h1>
        {description && <p>{description}</p>}
      </div>
      {action}
    </div>
  );
}

function OverviewPage() {
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [leads, setLeads] = useState<Lead[]>([]);
  const [opps, setOpps] = useState<Opportunity[]>([]);
  const [error, setError] = useState("");
  useEffect(() => {
    Promise.all([
      api.list<Account>("accounts"),
      api.list<Lead>("leads"),
      api.list<Opportunity>("opportunities"),
    ])
      .then(([a, l, o]) => {
        setAccounts(a.items);
        setLeads(l.items);
        setOpps(o.items);
      })
      .catch((e) => setError(e.message));
  }, []);
  const pipeline = opps.reduce((n, o) => n + Number(o.amount ?? 0), 0);
  return (
    <div className="page">
      <PageHeader
        eyebrow="MONDAY, YOUR WAY"
        title="Good morning"
        description="Here’s what’s happening across your workspace."
        action={
          <Link to="/opportunities" className="button primary">
            <Plus size={16} /> New opportunity
          </Link>
        }
      />
      {error && <Notice error={error} />}
      <section className="metric-grid">
        <Metric
          label="Open pipeline"
          value={money(pipeline)}
          note={`${opps.length} active opportunities`}
          accent="violet"
        />
        <Metric
          label="Active accounts"
          value={accounts.length.toLocaleString()}
          note="Across your workspace"
          accent="blue"
        />
        <Metric
          label="New leads"
          value={leads
            .filter((l) => l.status === "NEW")
            .length.toLocaleString()}
          note="Ready for first touch"
          accent="amber"
        />
        <Metric
          label="Win rate"
          value="—"
          note="Build history to see trends"
          accent="green"
        />
      </section>
      <section className="overview-grid">
        <div className="panel pipeline-panel">
          <div className="panel-heading">
            <div>
              <h3>Pipeline snapshot</h3>
              <p>Opportunity value by stage</p>
            </div>
            <Link to="/opportunities" className="subtle-link">
              View pipeline <ArrowUpRight size={14} />
            </Link>
          </div>
          <PipelineChart opportunities={opps} />
        </div>
        <div className="panel activity-panel">
          <div className="panel-heading">
            <div>
              <h3>Recent leads</h3>
              <p>People to follow up with</p>
            </div>
            <Link to="/leads" className="subtle-link">
              All leads <ArrowUpRight size={14} />
            </Link>
          </div>
          {leads.slice(0, 4).map((lead) => (
            <Link className="lead-row" key={lead.id} to={`/leads/${lead.id}`}>
              <span className="avatar pale">
                {initials(`${lead.firstName} ${lead.lastName}`)}
              </span>
              <span>
                <b>
                  {lead.firstName} {lead.lastName}
                </b>
                <small>{lead.company}</small>
              </span>
              <span className={`status-pill ${lead.status.toLowerCase()}`}>
                {title(lead.status)}
              </span>
            </Link>
          ))}
          {!leads.length && <EmptyCompact label="No leads yet" />}
        </div>
      </section>
      <section className="panel quick-actions">
        <div>
          <h3>Pick up where you left off</h3>
          <p>Move your customer work forward.</p>
        </div>
        <Link to="/leads" className="quick-action">
          <span className="quick-icon lavender">
            <Users size={17} />
          </span>
          <span>
            <b>Qualify new leads</b>
            <small>Review your new prospects</small>
          </span>
          <ArrowUpRight size={15} />
        </Link>
        <Link to="/accounts" className="quick-action">
          <span className="quick-icon blue-bg">
            <Building2 size={17} />
          </span>
          <span>
            <b>Browse accounts</b>
            <small>Get context on customers</small>
          </span>
          <ArrowUpRight size={15} />
        </Link>
        <Link to="/imports" className="quick-action">
          <span className="quick-icon peach">
            <FileUp size={17} />
          </span>
          <span>
            <b>Import accounts</b>
            <small>Bring in a CSV file</small>
          </span>
          <ArrowUpRight size={15} />
        </Link>
      </section>
    </div>
  );
}

function Metric({
  label,
  value,
  note,
  accent,
}: {
  label: string;
  value: string;
  note: string;
  accent: string;
}) {
  return (
    <div className={`metric-card ${accent}`}>
      <div className="metric-top">
        <span>{label}</span>
        <span className="metric-icon">
          <Activity size={16} />
        </span>
      </div>
      <strong>{value}</strong>
      <small>{note}</small>
    </div>
  );
}

const stages: Opportunity["stage"][] = [
  "PROSPECTING",
  "QUALIFICATION",
  "PROPOSAL",
  "NEGOTIATION",
  "CLOSED_WON",
  "CLOSED_LOST",
];
function PipelineChart({ opportunities }: { opportunities: Opportunity[] }) {
  return (
    <div className="mini-chart">
      {stages.slice(0, 5).map((stage, index) => {
        const total = opportunities
          .filter((o) => o.stage === stage)
          .reduce((n, o) => n + Number(o.amount ?? 0), 0);
        const max = Math.max(
          1,
          ...opportunities.map((o) => Number(o.amount ?? 0)),
        );
        return (
          <div className="chart-col" key={stage}>
            <div className="chart-value">{moneyShort(total)}</div>
            <div className="bar-track">
              <div
                className={`bar-fill bar-${index}`}
                style={{
                  height: `${Math.max(4, Math.min(100, (total / max) * 100))}%`,
                }}
              />
            </div>
            <span>{title(stage)}</span>
          </div>
        );
      })}
    </div>
  );
}

type ResourceConfig = {
  resource: CrmObject;
  label: string;
  title: string;
  subtitle: string;
  columns: string[];
  search: (record: any) => string;
  status?: string[];
};
const configs: Record<CrmObject, ResourceConfig> = {
  accounts: {
    resource: "accounts",
    label: "CUSTOMER DIRECTORY",
    title: "Accounts",
    subtitle: "Keep the organizations you work with close.",
    columns: [
      "Account name",
      "Industry",
      "Location",
      "Employees",
      "Annual revenue",
    ],
    search: (r) => `${r.name} ${r.industry ?? ""} ${r.billingCity ?? ""}`,
  },
  contacts: {
    resource: "contacts",
    label: "PEOPLE",
    title: "Contacts",
    subtitle: "Build relationships with the people behind every account.",
    columns: ["Contact", "Account", "Email", "Phone", "Title"],
    search: (r) =>
      `${r.firstName} ${r.lastName} ${r.email ?? ""} ${r.title ?? ""}`,
  },
  leads: {
    resource: "leads",
    label: "PROSPECTING",
    title: "Leads",
    subtitle: "Turn promising conversations into customer relationships.",
    columns: ["Lead", "Company", "Email", "Source", "Status"],
    search: (r) => `${r.firstName} ${r.lastName} ${r.company} ${r.email ?? ""}`,
  },
  opportunities: {
    resource: "opportunities",
    label: "REVENUE",
    title: "Opportunities",
    subtitle: "Track every deal as it moves toward a decision.",
    columns: ["Opportunity", "Account", "Stage", "Amount", "Close date"],
    search: (r) => `${r.name} ${r.stage}`,
  },
};

function RecordsPage({ resource }: { resource: CrmObject }) {
  const config = configs[resource];
  const [items, setItems] = useState<any[]>([]);
  const [query, setQuery] = useState("");
  const [busy, setBusy] = useState(true);
  const [error, setError] = useState("");
  const [showCreate, setShowCreate] = useState(false);
  const [status, setStatus] = useState("");
  const [sortAscending, setSortAscending] = useState(true);
  const [nextCursor, setNextCursor] = useState<string | null>(null);
  const load = () => {
    setBusy(true);
    api
      .list<any>(resource, status ? { status } : {})
      .then((page) => {
        setItems(page.items);
        setNextCursor(page.nextCursor);
      })
      .catch((e) => setError(e.message))
      .finally(() => setBusy(false));
  };
  useEffect(load, [resource, status]);
  const filtered = items
    .filter((r) => config.search(r).toLowerCase().includes(query.toLowerCase()))
    .sort(
      (a, b) =>
        config.search(a).localeCompare(config.search(b)) *
        (sortAscending ? 1 : -1),
    );
  async function loadMore() {
    if (!nextCursor) return;
    setBusy(true);
    try {
      const page = await api.list<any>(resource, {
        ...(status ? { status } : {}),
        cursor: nextCursor,
      });
      setItems((v) => [...v, ...page.items]);
      setNextCursor(page.nextCursor);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <div className="page">
      <PageHeader
        eyebrow={config.label}
        title={config.title}
        description={config.subtitle}
        action={
          <button
            className="button primary"
            onClick={() => setShowCreate(true)}
          >
            <Plus size={16} /> Add {singular(resource)}
          </button>
        }
      />
      <div className="panel table-panel">
        <div className="table-toolbar">
          <div className="search-box">
            <Search size={16} />
            <input
              placeholder={`Search ${config.title.toLowerCase()}…`}
              value={query}
              onChange={(e) => setQuery(e.target.value)}
            />
            {query && (
              <button onClick={() => setQuery("")} aria-label="Clear search">
                <X size={14} />
              </button>
            )}
          </div>
          <div className="toolbar-actions">
            <button
              className="button secondary small"
              onClick={() => setSortAscending((v) => !v)}
            >
              {sortAscending ? <ArrowUp size={14} /> : <ArrowDown size={14} />}
              Sort by name
            </button>
          </div>
        </div>
        {resource === "leads" && (
          <div className="status-tabs">
            {[
              "",
              "NEW",
              "CONTACTED",
              "QUALIFIED",
              "UNQUALIFIED",
              "CONVERTED",
            ].map((s) => (
              <button
                key={s}
                className={status === s ? "selected" : ""}
                onClick={() => setStatus(s)}
              >
                {s || "All leads"}
              </button>
            ))}
          </div>
        )}
        {error && <Notice error={error} />}
        {busy && !items.length ? (
          <Loading />
        ) : filtered.length ? (
          <>
            <div className="table-scroll">
              <table>
                <thead>
                  <tr>
                    {config.columns.map((c) => (
                      <th key={c}>{c}</th>
                    ))}
                    <th />
                  </tr>
                </thead>
                <tbody>
                  {filtered.map((r: any) => (
                    <RecordRow key={r.id} resource={resource} record={r} />
                  ))}
                </tbody>
              </table>
            </div>
            {nextCursor && (
              <div className="load-more">
                <button
                  disabled={busy}
                  className="button secondary small"
                  onClick={() => void loadMore()}
                >
                  {busy ? "Loading…" : "Load more records"}
                </button>
              </div>
            )}
          </>
        ) : (
          <EmptyState
            title={
              query
                ? "No matches found"
                : `No ${config.title.toLowerCase()} yet`
            }
            text={
              query
                ? "Try a different search."
                : `Add your first ${singular(resource)} to get started.`
            }
            action={
              !query ? (
                <button
                  className="button secondary small"
                  onClick={() => setShowCreate(true)}
                >
                  <Plus size={14} /> Add {singular(resource)}
                </button>
              ) : undefined
            }
          />
        )}
      </div>
      {showCreate && (
        <div
          className="modal-backdrop"
          onMouseDown={(e) => {
            if (e.target === e.currentTarget) setShowCreate(false);
          }}
        >
          <section
            className="panel modal-card"
            role="dialog"
            aria-modal="true"
            aria-label={`New ${singular(resource)}`}
          >
            <RecordForm
              resource={resource}
              onClose={() => setShowCreate(false)}
              onSaved={(record) => {
                setItems([record, ...items]);
                setShowCreate(false);
              }}
            />
          </section>
        </div>
      )}
    </div>
  );
}

function RecordRow({ resource, record }: { resource: CrmObject; record: any }) {
  const fields =
    resource === "accounts"
      ? [
          <b>{record.name}</b>,
          record.industry || "—",
          [record.billingCity, record.billingCountry]
            .filter(Boolean)
            .join(", ") || "—",
          record.employeeCount?.toLocaleString() || "—",
          money(record.annualRevenue),
        ]
      : resource === "contacts"
        ? [
            <span className="person-cell">
              <span className="avatar tiny">
                {initials(`${record.firstName} ${record.lastName}`)}
              </span>
              <b>
                {record.firstName} {record.lastName}
              </b>
            </span>,
            record.accountId ? (
              <span className="text-link">View account</span>
            ) : (
              "—"
            ),
            record.email || "—",
            record.phone || "—",
            record.title || "—",
          ]
        : resource === "leads"
          ? [
              <span className="person-cell">
                <span className="avatar tiny">
                  {initials(`${record.firstName} ${record.lastName}`)}
                </span>
                <b>
                  {record.firstName} {record.lastName}
                </b>
              </span>,
              record.company,
              record.email || "—",
              record.source || "—",
              <span className={`status-pill ${record.status.toLowerCase()}`}>
                {title(record.status)}
              </span>,
            ]
          : [
              <b>{record.name}</b>,
              <span className="text-link">Account</span>,
              <span className={`stage-pill ${record.stage.toLowerCase()}`}>
                {title(record.stage)}
              </span>,
              money(record.amount),
              record.closeDate || "—",
            ];
  return (
    <tr>
      {fields.map((cell, i) => (
        <td key={i}>{cell}</td>
      ))}
      <td>
        <Link
          className="row-open"
          to={`/${resource}/${record.id}`}
          aria-label={`Open ${record.name ?? record.firstName}`}
        >
          <ArrowUpRight size={16} />
        </Link>
      </td>
    </tr>
  );
}

function PipelinePage() {
  const [items, setItems] = useState<Opportunity[]>([]);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(true);
  const load = () =>
    Promise.all([
      api.list<Opportunity>("opportunities"),
      api.list<Account>("accounts"),
    ])
      .then(([o, a]) => {
        setItems(o.items);
        setAccounts(a.items);
      })
      .catch((e) => setError(e.message))
      .finally(() => setBusy(false));
  useEffect(() => {
    void load();
  }, []);
  const accountName = (id: string) =>
    accounts.find((a) => a.id === id)?.name ?? "Account";
  async function move(id: string, stage: Opportunity["stage"]) {
    try {
      const updated = await request<Opportunity>(
        `/api/v1/opportunities/${id}/stage`,
        { method: "PATCH", body: JSON.stringify({ stage }) },
      );
      setItems((v) => v.map((o) => (o.id === id ? updated : o)));
    } catch (e) {
      setError((e as Error).message);
    }
  }
  return (
    <div className="page">
      <PageHeader
        eyebrow="DEAL MOMENTUM"
        title="Pipeline"
        description="See what’s moving, and what needs a little attention."
        action={
          <Link className="button primary" to="/opportunities/new">
            <Plus size={16} /> New opportunity
          </Link>
        }
      />
      {error && <Notice error={error} />}
      <div className="pipeline-summary">
        <div>
          <span>Total pipeline</span>
          <b>
            {money(
              items
                .filter((o) => !o.stage.startsWith("CLOSED"))
                .reduce((n, o) => n + Number(o.amount ?? 0), 0),
            )}
          </b>
        </div>
        <div>
          <span>Open deals</span>
          <b>{items.filter((o) => !o.stage.startsWith("CLOSED")).length}</b>
        </div>
        <div>
          <span>Won this period</span>
          <b>{items.filter((o) => o.stage === "CLOSED_WON").length}</b>
        </div>
      </div>
      {busy ? (
        <Loading />
      ) : (
        <div className="kanban">
          {stages.map((stage, index) => {
            const deals = items.filter((o) => o.stage === stage);
            return (
              <section className="kanban-column" key={stage}>
                <div className="kanban-heading">
                  <span className={`stage-dot dot-${index}`} />
                  <b>{title(stage)}</b>
                  <span className="deal-count">{deals.length}</span>
                  <span className="column-total">
                    {moneyShort(
                      deals.reduce((n, o) => n + Number(o.amount ?? 0), 0),
                    )}
                  </span>
                </div>
                <div className="deal-list">
                  {deals.map((o) => (
                    <article className="deal-card" key={o.id}>
                      <Link to={`/opportunities/${o.id}`}>
                        <b>{o.name}</b>
                        <span>{accountName(o.accountId)}</span>
                      </Link>
                      <div className="deal-card-bottom">
                        <strong>{money(o.amount)}</strong>
                        <span>
                          {o.closeDate
                            ? new Date(
                                `${o.closeDate}T00:00:00`,
                              ).toLocaleDateString("en", {
                                month: "short",
                                day: "numeric",
                              })
                            : "No close date"}
                        </span>
                      </div>
                      <div className="deal-progress">
                        <i style={{ width: `${o.probability}%` }} />
                      </div>
                      <select
                        aria-label={`Move ${o.name} to stage`}
                        value={o.stage}
                        onChange={(e) =>
                          void move(
                            o.id,
                            e.target.value as Opportunity["stage"],
                          )
                        }
                      >
                        {stages.map((s) => (
                          <option key={s} value={s}>
                            {title(s)}
                          </option>
                        ))}
                      </select>
                    </article>
                  ))}
                  {!deals.length && (
                    <div className="column-empty">No deals in this stage</div>
                  )}
                </div>
              </section>
            );
          })}
        </div>
      )}
    </div>
  );
}

function CreateRecordPage({
  resource: fixedResource,
}: {
  resource?: CrmObject;
}) {
  const { resource: pathResource } = useParams();
  const navigate = useNavigate();
  const resource = fixedResource ?? (pathResource as CrmObject);
  if (!configs[resource]) return <Navigate to="/" replace />;
  return (
    <div className="page">
      <div className="back-link">
        <Link to={`/${resource}`}>
          <ArrowDown className="back-arrow" size={14} /> Back to{" "}
          {configs[resource].title}
        </Link>
      </div>
      <PageHeader
        eyebrow={configs[resource].label}
        title={`New ${singular(resource)}`}
        description="Add a record to your workspace."
      />
      <section className="panel detail-card create-record">
        <RecordForm
          resource={resource}
          onSaved={(record) => navigate(`/${resource}/${record.id}`)}
        />
      </section>
    </div>
  );
}

function RecordDetailPage() {
  const { resource: pathResource, id } = useParams();
  const resource = pathResource as CrmObject;
  const config = configs[resource];
  const [record, setRecord] = useState<any>();
  const [editing, setEditing] = useState(false);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(true);
  const [converting, setConverting] = useState(false);
  const navigate = useNavigate();
  useEffect(() => {
    if (!config || !id) return;
    api
      .get<any>(resource, id)
      .then(setRecord)
      .catch((e) => setError(e.message))
      .finally(() => setBusy(false));
  }, [id, resource]);
  if (!config) return <Navigate to="/" replace />;
  if (busy)
    return (
      <div className="page">
        <Loading />
      </div>
    );
  if (!record)
    return (
      <div className="page">
        <PageHeader eyebrow={config.label} title="Record unavailable" />
        <Notice error={error || "This record could not be loaded."} />
        <Link to={`/${resource}`} className="button secondary">
          Back to {config.title}
        </Link>
      </div>
    );
  const titleText =
    resource === "contacts" || resource === "leads"
      ? `${record.firstName} ${record.lastName}`
      : record.name;
  const fields: [string, string][] = Object.entries(record)
    .filter(
      ([k, v]) =>
        ![
          "id",
          "tenantId",
          "ownerId",
          "createdBy",
          "customFields",
          "updatedAt",
        ].includes(k) &&
        v !== null &&
        v !== undefined,
    )
    .map(([k, v]) => [
      title(k),
      typeof v === "object" ? JSON.stringify(v) : String(v),
    ]);
  async function convert() {
    setConverting(true);
    try {
      const result = await request<any>(`/api/v1/leads/${id}/convert`, {
        method: "POST",
        body: JSON.stringify({
          createOpportunity: true,
          opportunityName: `${record.company} opportunity`,
        }),
      });
      navigate(
        `/opportunities/${result.opportunity?.id ?? result.account?.id}`,
      );
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setConverting(false);
    }
  }
  return (
    <div className="page">
      <div className="back-link">
        <Link to={`/${resource}`}>
          <ArrowDown className="back-arrow" size={14} /> Back to {config.title}
        </Link>
      </div>
      <PageHeader
        eyebrow={config.label}
        title={titleText}
        description={`${singular(resource)} record`}
        action={
          <>
            <button
              onClick={() => setEditing((v) => !v)}
              className="button secondary"
            >
              {editing ? "Cancel" : "Edit record"}
            </button>
            {resource === "leads" && record.status !== "CONVERTED" && (
              <button
                onClick={() => void convert()}
                disabled={converting}
                className="button primary"
              >
                <Sparkles size={15} />
                {converting ? "Converting…" : "Convert lead"}
              </button>
            )}
          </>
        }
      />
      {error && <Notice error={error} />}
      <div className="detail-layout">
        <section className="panel detail-card">
          <div className="panel-heading">
            <div>
              <h3>Record details</h3>
              <p>Core information and ownership</p>
            </div>
          </div>
          {editing ? (
            <RecordForm
              resource={resource}
              existing={record}
              onSaved={(updated) => {
                setRecord(updated);
                setEditing(false);
              }}
            />
          ) : (
            <div className="detail-fields">
              {fields.map(([label, value]) => (
                <div key={label}>
                  <span>{label}</span>
                  <b>{value}</b>
                </div>
              ))}
            </div>
          )}
        </section>
        <aside className="panel side-card">
          <span className="quick-icon lavender">
            <Activity size={18} />
          </span>
          <h3>Activity timeline</h3>
          <p>Updates and interactions for this record will appear here.</p>
          <div className="timeline-empty">
            <span />
            <small>Created in Tenantly</small>
          </div>
        </aside>
      </div>
    </div>
  );
}

const fieldSets: Record<
  CrmObject,
  { key: string; label: string; type: string; options?: string[] }[]
> = {
  accounts: [
    { key: "name", label: "Account name", type: "text" },
    { key: "industry", label: "Industry", type: "text" },
    { key: "website", label: "Website", type: "url" },
    { key: "phone", label: "Phone", type: "tel" },
    { key: "annualRevenue", label: "Annual revenue", type: "number" },
    { key: "employeeCount", label: "Employees", type: "number" },
    { key: "billingCity", label: "Billing city", type: "text" },
    { key: "billingCountry", label: "Billing country", type: "text" },
  ],
  contacts: [
    { key: "accountId", label: "Account", type: "account" },
    { key: "firstName", label: "First name", type: "text" },
    { key: "lastName", label: "Last name", type: "text" },
    { key: "email", label: "Email", type: "email" },
    { key: "phone", label: "Phone", type: "tel" },
    { key: "title", label: "Job title", type: "text" },
  ],
  leads: [
    { key: "firstName", label: "First name", type: "text" },
    { key: "lastName", label: "Last name", type: "text" },
    { key: "company", label: "Company", type: "text" },
    { key: "email", label: "Email", type: "email" },
    { key: "phone", label: "Phone", type: "tel" },
    { key: "title", label: "Job title", type: "text" },
    { key: "source", label: "Source", type: "text" },
  ],
  opportunities: [
    { key: "name", label: "Opportunity name", type: "text" },
    { key: "accountId", label: "Account", type: "account" },
    { key: "stage", label: "Stage", type: "stage" },
    { key: "amount", label: "Amount", type: "number" },
    { key: "probability", label: "Probability (%)", type: "number" },
    { key: "closeDate", label: "Close date", type: "date" },
    { key: "description", label: "Description", type: "textarea" },
  ],
};

function RecordForm({
  resource,
  existing,
  onClose,
  onSaved,
}: {
  resource: CrmObject;
  existing?: any;
  onClose?: () => void;
  onSaved: (record: any) => void;
}) {
  const [values, setValues] = useState<Record<string, any>>(existing ?? {});
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [accounts, setAccounts] = useState<Account[]>([]);
  const [defs, setDefs] = useState<CustomFieldDefinition[]>([]);
  useEffect(() => {
    if (resource === "opportunities" || resource === "contacts")
      api
        .list<Account>("accounts")
        .then((p) => setAccounts(p.items))
        .catch(() => undefined);
    const objectType = (
      {
        accounts: "ACCOUNT",
        contacts: "CONTACT",
        leads: "LEAD",
        opportunities: "OPPORTUNITY",
      } as const
    )[resource];
    request<CustomFieldDefinition[]>(
      `/api/v1/custom-fields?objectType=${objectType}`,
    )
      .then(setDefs)
      .catch(() => undefined);
  }, [resource]);
  function set(key: string, value: any) {
    setValues((v) => ({ ...v, [key]: value }));
  }
  async function submit(e: FormEvent) {
    e.preventDefault();
    setError("");
    setBusy(true);
    try {
      const typedCustomFields = Object.fromEntries(
        defs
          .filter(
            (d) =>
              values.customFields?.[d.fieldKey] !== undefined &&
              values.customFields?.[d.fieldKey] !== "",
          )
          .map((d) => [
            d.fieldKey,
            d.fieldType === "NUMBER"
              ? Number(values.customFields[d.fieldKey])
              : values.customFields[d.fieldKey],
          ]),
      );
      let body = Object.fromEntries(
        [
          ...fieldSets[resource].map((field) => [field.key, values[field.key]]),
          ["customFields", typedCustomFields],
        ].filter(([, value]) => value !== undefined),
      );
      if (resource === "accounts")
        body = {
          ...body,
          annualRevenue: body.annualRevenue ? Number(body.annualRevenue) : null,
          employeeCount: body.employeeCount ? Number(body.employeeCount) : null,
        };
      if (resource === "opportunities")
        body = {
          ...body,
          amount: body.amount ? Number(body.amount) : null,
          probability: body.probability ? Number(body.probability) : null,
        };
      const saved = existing
        ? await api.update(resource, existing.id, body)
        : await api.create(resource, body);
      onSaved(saved);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }
  return (
    <form className="record-form" onSubmit={submit}>
      {!existing && (
        <div className="form-title">
          <div>
            <h3>New {singular(resource)}</h3>
            <p>Start with the essentials. You can add detail later.</p>
          </div>
          {onClose && (
            <button
              type="button"
              className="icon-button"
              onClick={onClose}
              aria-label="Close"
            >
              <X size={17} />
            </button>
          )}
        </div>
      )}
      <div className="form-grid">
        {fieldSets[resource].map((field) => (
          <label key={field.key}>
            {field.label}
            {field.type === "account" ? (
              <select
                required
                value={values[field.key] ?? ""}
                onChange={(e) => set(field.key, e.target.value)}
              >
                <option value="">Select account</option>
                {accounts.map((a) => (
                  <option key={a.id} value={a.id}>
                    {a.name}
                  </option>
                ))}
              </select>
            ) : field.type === "stage" ? (
              <select
                value={values[field.key] ?? "PROSPECTING"}
                onChange={(e) => set(field.key, e.target.value)}
              >
                {stages.map((s) => (
                  <option key={s} value={s}>
                    {title(s)}
                  </option>
                ))}
              </select>
            ) : field.type === "textarea" ? (
              <textarea
                value={values[field.key] ?? ""}
                onChange={(e) => set(field.key, e.target.value)}
              />
            ) : (
              <input
                required={["name", "firstName", "lastName", "company"].includes(
                  field.key,
                )}
                type={field.type}
                value={values[field.key] ?? ""}
                onChange={(e) => set(field.key, e.target.value)}
              />
            )}
          </label>
        ))}
        {defs.map((d) => (
          <label key={d.id}>
            {d.label}
            {d.fieldType === "BOOLEAN" ? (
              <input
                type="checkbox"
                checked={Boolean(values.customFields?.[d.fieldKey])}
                onChange={(e) =>
                  set("customFields", {
                    ...values.customFields,
                    [d.fieldKey]: e.target.checked,
                  })
                }
              />
            ) : d.fieldType === "PICKLIST" ? (
              <select
                required={d.required}
                value={values.customFields?.[d.fieldKey] ?? ""}
                onChange={(e) =>
                  set("customFields", {
                    ...values.customFields,
                    [d.fieldKey]: e.target.value,
                  })
                }
              >
                <option value="">Select…</option>
                {d.picklistOptions?.map((o) => (
                  <option key={o}>{o}</option>
                ))}
              </select>
            ) : (
              <input
                required={d.required}
                type={
                  d.fieldType === "NUMBER"
                    ? "number"
                    : d.fieldType === "DATE"
                      ? "date"
                      : "text"
                }
                value={values.customFields?.[d.fieldKey] ?? ""}
                onChange={(e) =>
                  set("customFields", {
                    ...values.customFields,
                    [d.fieldKey]: e.target.value,
                  })
                }
              />
            )}
          </label>
        ))}
      </div>
      {error && <Notice error={error} />}
      <div className="form-actions">
        {onClose && (
          <button type="button" onClick={onClose} className="button secondary">
            Cancel
          </button>
        )}
        <button className="button primary" disabled={busy}>
          {busy
            ? "Saving…"
            : existing
              ? "Save changes"
              : `Create ${singular(resource)}`}
        </button>
      </div>
    </form>
  );
}

function CustomFieldsPage() {
  const [objectType, setObjectType] = useState("ACCOUNT");
  const [defs, setDefs] = useState<CustomFieldDefinition[]>([]);
  const [error, setError] = useState("");
  const [label, setLabel] = useState("");
  const [fieldKey, setFieldKey] = useState("");
  const [fieldType, setFieldType] =
    useState<CustomFieldDefinition["fieldType"]>("TEXT");
  const [required, setRequired] = useState(false);
  const [options, setOptions] = useState("");
  const [busy, setBusy] = useState(false);
  const load = () =>
    request<CustomFieldDefinition[]>(
      `/api/v1/custom-fields?objectType=${objectType}`,
    )
      .then(setDefs)
      .catch((e) => setError(e.message));
  useEffect(() => {
    void load();
  }, [objectType]);
  async function create(e: FormEvent) {
    e.preventDefault();
    setBusy(true);
    setError("");
    try {
      await request("/api/v1/custom-fields", {
        method: "POST",
        body: JSON.stringify({
          objectType,
          fieldKey,
          label,
          fieldType,
          required,
          picklistOptions:
            fieldType === "PICKLIST"
              ? options
                  .split(",")
                  .map((s) => s.trim())
                  .filter(Boolean)
              : [],
        }),
      });
      setLabel("");
      setFieldKey("");
      setOptions("");
      await load();
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }
  async function remove(id: string) {
    try {
      await request(`/api/v1/custom-fields/${id}`, { method: "DELETE" });
      setDefs((d) => d.filter((v) => v.id !== id));
    } catch (e) {
      setError((e as Error).message);
    }
  }
  return (
    <div className="page">
      <PageHeader
        eyebrow="WORKSPACE SETTINGS"
        title="Custom fields"
        description="Capture the information that makes your customer process yours."
      />
      <div className="settings-layout">
        <section className="panel field-list">
          <div className="panel-heading">
            <div>
              <h3>Field definitions</h3>
              <p>Choose an object to see its extra fields.</p>
            </div>
            <select
              className="select-compact"
              value={objectType}
              onChange={(e) => setObjectType(e.target.value)}
            >
              {["ACCOUNT", "CONTACT", "LEAD", "OPPORTUNITY"].map((o) => (
                <option key={o}>{o}</option>
              ))}
            </select>
          </div>
          {error && <Notice error={error} />}
          <div className="field-table-head">
            <span>FIELD</span>
            <span>TYPE</span>
            <span>REQUIRED</span>
            <span />
          </div>
          {defs.map((d) => (
            <div className="field-row" key={d.id}>
              <span>
                <b>{d.label}</b>
                <small>{d.fieldKey}</small>
              </span>
              <span className="type-badge">{title(d.fieldType)}</span>
              <span>{d.required ? "Yes" : "No"}</span>
              <button
                className="icon-button danger-hover"
                onClick={() => void remove(d.id)}
                aria-label={`Remove ${d.label}`}
              >
                <X size={15} />
              </button>
            </div>
          ))}
          {!defs.length && (
            <EmptyCompact label="No custom fields for this object" />
          )}
        </section>
        <form className="panel add-field" onSubmit={create}>
          <span className="quick-icon lavender">
            <Settings2 size={18} />
          </span>
          <h3>Add a field</h3>
          <p>Definitions are validated on every record write.</p>
          <label>
            Field label
            <input
              required
              value={label}
              onChange={(e) => {
                setLabel(e.target.value);
                setFieldKey(
                  e.target.value
                    .toLowerCase()
                    .replace(/[^a-z0-9]+/g, "_")
                    .replace(/^_|_$/g, ""),
                );
              }}
              placeholder="Customer segment"
            />
          </label>
          <label>
            API key
            <input
              required
              pattern="[a-z][a-z0-9_]{0,63}"
              value={fieldKey}
              onChange={(e) => setFieldKey(e.target.value)}
              placeholder="customer_segment"
            />
          </label>
          <label>
            Field type
            <select
              value={fieldType}
              onChange={(e) =>
                setFieldType(
                  e.target.value as CustomFieldDefinition["fieldType"],
                )
              }
            >
              {["TEXT", "NUMBER", "DATE", "BOOLEAN", "PICKLIST"].map((t) => (
                <option key={t}>{t}</option>
              ))}
            </select>
          </label>
          {fieldType === "PICKLIST" && (
            <label>
              Options, comma separated
              <input
                required
                value={options}
                onChange={(e) => setOptions(e.target.value)}
                placeholder="SMB, Mid-market, Enterprise"
              />
            </label>
          )}
          <label className="check-label">
            <input
              type="checkbox"
              checked={required}
              onChange={(e) => setRequired(e.target.checked)}
            />{" "}
            Required for this object
          </label>
          <button disabled={busy} className="button primary full">
            <Plus size={15} />
            {busy ? "Adding…" : "Add field"}
          </button>
        </form>
      </div>
    </div>
  );
}

function ImportsPage() {
  const [file, setFile] = useState<File | null>(null);
  const [job, setJob] = useState<ImportJob | null>(null);
  const [error, setError] = useState("");
  const [busy, setBusy] = useState(false);
  const [dragging, setDragging] = useState(false);
  async function upload(e: FormEvent) {
    e.preventDefault();
    if (!file) return;
    setBusy(true);
    setError("");
    try {
      const data = new FormData();
      data.append("file", file);
      const next = await request<ImportJob>("/api/v1/imports/accounts", {
        method: "POST",
        body: data,
      });
      setJob(next);
    } catch (e) {
      setError((e as Error).message);
    } finally {
      setBusy(false);
    }
  }
  useEffect(() => {
    if (!job || ["COMPLETED", "FAILED"].includes(job.status)) return;
    const timer = setInterval(
      () =>
        request<ImportJob>(`/api/v1/imports/accounts/${job.id}`)
          .then(setJob)
          .catch((e) => setError(e.message)),
      2000,
    );
    return () => clearInterval(timer);
  }, [job]);
  return (
    <div className="page">
      <PageHeader
        eyebrow="DATA TOOLS"
        title="Import accounts"
        description="Bring your account list into Tenantly with a simple CSV."
      />
      <div className="imports-layout">
        <section className="panel import-panel">
          <div className="upload-icon">
            <FileUp size={22} />
          </div>
          <h3>Upload an account CSV</h3>
          <p>
            Use a CSV with these headers:{" "}
            <code>name, industry, website, phone</code>
          </p>
          <form onSubmit={(e) => void upload(e)}>
            <label
              className={`drop-zone${dragging ? " dragging" : ""}`}
              onDragOver={(e) => {
                e.preventDefault();
                setDragging(true);
              }}
              onDragLeave={() => setDragging(false)}
              onDrop={(e) => {
                e.preventDefault();
                setDragging(false);
                setFile(e.dataTransfer.files[0] ?? null);
              }}
            >
              <input
                type="file"
                accept=".csv,text/csv"
                onChange={(e) => setFile(e.target.files?.[0] ?? null)}
              />
              <span className="upload-cloud">
                <FileUp size={19} />
              </span>
              <b>{file?.name ?? "Choose a CSV file"}</b>
              <small>
                {file
                  ? `${(file.size / 1024).toFixed(1)} KB · Ready to import`
                  : "or drag it here · max 5 MB"}
              </small>
            </label>
            {error && <Notice error={error} />}
            <button disabled={!file || busy} className="button primary full">
              {busy ? "Uploading…" : "Start import"}
              <ArrowUpRight size={15} />
            </button>
          </form>
        </section>
        <aside className="panel import-help">
          <h3>Before you import</h3>
          <ul>
            <li>
              <Check size={15} /> Use UTF-8 encoded CSV files
            </li>
            <li>
              <Check size={15} /> Include a header row
            </li>
            <li>
              <Check size={15} /> Account name is required
            </li>
            <li>
              <Check size={15} /> Maximum file size is 5 MB
            </li>
          </ul>
          <div className="sample-csv">
            <div>
              <span>name</span>
              <span>industry</span>
              <span>website</span>
            </div>
            <div>
              <span>Northstar Labs</span>
              <span>Technology</span>
              <span>northstar.io</span>
            </div>
          </div>
          <a
            className="subtle-link"
            href="data:text/csv;charset=utf-8,name%2Cindustry%2Cwebsite%2Cphone%0ANorthstar%20Labs%2CTechnology%2Chttps%3A%2F%2Fnorthstar.io%2C%2B1%20555%20010%200100"
            download="tenantly-accounts-template.csv"
          >
            Download template <ArrowDown size={13} />
          </a>
        </aside>
      </div>
      {job && (
        <section className="panel import-result">
          <div className="panel-heading">
            <div>
              <h3>Import progress</h3>
              <p>Job {job.id.slice(0, 8)}</p>
            </div>
            <span className={`status-pill ${job.status.toLowerCase()}`}>
              {title(job.status)}
            </span>
          </div>
          <div className="import-stats">
            <div>
              <b>{job.rowsTotal}</b>
              <small>Rows</small>
            </div>
            <div>
              <b>{job.rowsSucceeded}</b>
              <small>Imported</small>
            </div>
            <div>
              <b>{job.rowsFailed}</b>
              <small>Needs review</small>
            </div>
          </div>
          <div className="progress-track">
            <i
              style={{
                width: `${job.rowsTotal ? Math.min(100, ((job.rowsSucceeded + job.rowsFailed) / job.rowsTotal) * 100) : 0}%`,
              }}
            />
          </div>
          {job.errors?.length > 0 && (
            <div className="import-errors">
              <b>Rows that need attention</b>
              {job.errors.slice(0, 5).map((er, i) => (
                <div key={i}>
                  Row {er.rowNumber}: {er.message}
                </div>
              ))}
            </div>
          )}
        </section>
      )}
    </div>
  );
}

function Notice({ error }: { error: string }) {
  return (
    <div className="notice-error" role="alert">
      <span>{error}</span>
      <button
        aria-label="Dismiss"
        onClick={(e) => e.currentTarget.parentElement?.remove()}
      >
        <X size={15} />
      </button>
    </div>
  );
}
function Loading() {
  return (
    <div className="loading-state">
      <span className="spinner" />
      Loading your workspace…
    </div>
  );
}
function EmptyState({
  title: heading,
  text,
  action,
}: {
  title: string;
  text: string;
  action?: ReactNode;
}) {
  return (
    <div className="empty-state">
      <span className="empty-illustration">
        <Sparkles size={19} />
      </span>
      <h3>{heading}</h3>
      <p>{text}</p>
      {action}
    </div>
  );
}
function EmptyCompact({ label }: { label: string }) {
  return <div className="empty-compact">{label}</div>;
}
function singular(resource: CrmObject) {
  return resource === "opportunities" ? "opportunity" : resource.slice(0, -1);
}
function title(value: string) {
  return value
    .split(/[_ -]/)
    .filter(Boolean)
    .map((s) => s[0].toUpperCase() + s.slice(1).toLowerCase())
    .join(" ");
}
function initials(value: string) {
  return value
    .split(/\s+/)
    .slice(0, 2)
    .map((v) => v[0] ?? "")
    .join("")
    .toUpperCase();
}
function money(value?: number | string | null) {
  return value == null || value === ""
    ? "—"
    : new Intl.NumberFormat("en-US", {
        style: "currency",
        currency: "USD",
        maximumFractionDigits: 0,
      }).format(Number(value));
}
function moneyShort(value: number) {
  if (value >= 1_000_000) return `$${(value / 1_000_000).toFixed(1)}m`;
  if (value >= 1_000) return `$${(value / 1_000).toFixed(0)}k`;
  return value ? `$${value}` : "—";
}

export default App;
