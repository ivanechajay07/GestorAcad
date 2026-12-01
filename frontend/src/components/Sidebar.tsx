import React, { useEffect, useRef, useState } from 'react';
import { createPortal } from 'react-dom';
import { Link, NavLink, useLocation } from 'react-router-dom';
import { useAuth } from '../contexts/AuthContext';
import { universityService } from '../services/universityService';
import { NAV_SECTIONS } from '../config/navigation';
import { formatRoleName } from '../utils/roleFormatters';
import { GraduationCap, ChevronDown, ChevronLeft, ChevronRight, LogOut, X } from 'lucide-react';

interface SidebarProps {
  collapsed?: boolean;
  mobile?: boolean;
  open?: boolean;
  onClose?: () => void;
  onToggleCollapse?: () => void;
}

interface SidebarTooltip {
  label: string;
  top: number;
  left: number;
}

export const Sidebar: React.FC<SidebarProps> = ({
  collapsed = false,
  mobile = false,
  open = false,
  onClose,
  onToggleCollapse,
}) => {
  const { hasPermission, roles, user, logout } = useAuth();
  const location = useLocation();
  const [closedSections, setClosedSections] = useState<Record<string, boolean>>({});
  const [openSubmenus, setOpenSubmenus] = useState<Record<string, boolean>>({});
  const [uniName, setUniName] = useState('');
  const [tooltip, setTooltip] = useState<SidebarTooltip | null>(null);
  const [loggingOut, setLoggingOut] = useState(false);
  const asideRef = useRef<HTMLElement>(null);
  const closeButtonRef = useRef<HTMLButtonElement>(null);
  const previousFocusRef = useRef<HTMLElement | null>(null);
  const onCloseRef = useRef(onClose);

  useEffect(() => {
    onCloseRef.current = onClose;
  }, [onClose]);

  useEffect(() => {
    if (!mobile || !open) return;
    previousFocusRef.current = document.activeElement as HTMLElement | null;
    const previousOverflow = document.body.style.overflow;
    const main = document.querySelector<HTMLElement>('.app-main');
    const previousMainOverflow = main?.style.overflow ?? '';
    document.body.style.overflow = 'hidden';
    if (main) main.style.overflow = 'hidden';
    const focusTimer = window.setTimeout(() => closeButtonRef.current?.focus(), 60);

    const handleKeyDown = (event: KeyboardEvent) => {
      if (event.key === 'Escape') {
        event.preventDefault();
        onCloseRef.current?.();
        return;
      }
      if (event.key !== 'Tab') return;
      const focusables = Array.from(
        asideRef.current?.querySelectorAll<HTMLElement>(
          'a[href], button:not([disabled]), [tabindex]:not([tabindex="-1"])'
        ) ?? []
      ).filter((element) => element.getClientRects().length > 0 && !element.closest('.nav-list.is-collapsed'));
      if (focusables.length === 0) return;
      const first = focusables[0];
      const last = focusables[focusables.length - 1];
      if (event.shiftKey && document.activeElement === first) {
        event.preventDefault();
        last.focus();
      } else if (!event.shiftKey && document.activeElement === last) {
        event.preventDefault();
        first.focus();
      }
    };

    document.addEventListener('keydown', handleKeyDown);
    return () => {
      window.clearTimeout(focusTimer);
      document.body.style.overflow = previousOverflow;
      if (main) main.style.overflow = previousMainOverflow;
      document.removeEventListener('keydown', handleKeyDown);
      const focusTarget = previousFocusRef.current && previousFocusRef.current !== document.body
        ? previousFocusRef.current
        : document.querySelector<HTMLElement>('.header-menu-btn');
      focusTarget?.focus?.();
    };
  }, [mobile, open]);

  const canViewUniversity = hasPermission('UNIVERSIDAD_VIEW');

  useEffect(() => {
    if (!canViewUniversity) {
      setUniName('');
      return;
    }
    let mounted = true;
    universityService
      .getActiveUniversity()
      .then((res) => {
        if (mounted && res.success && res.data) {
          setUniName(res.data.name || res.data.shortName || '');
        }
      })
      .catch(() => undefined);
    return () => {
      mounted = false;
    };
  }, [canViewUniversity]);

  const hasAnyRole = (...allowed: string[]) => roles.some((r) => allowed.includes(r));
  const primaryRole = roles.find((role) => role === 'ROLE_UNIVERSIDAD') ?? roles[0];
  const primaryRoleLabel = primaryRole ? formatRoleName(primaryRole) : 'Sesión activa';
  const userInitials = `${user?.firstName?.[0] ?? ''}${user?.lastName?.[0] ?? ''}`.toUpperCase() || 'GA';

  const handleLogout = async () => {
    if (loggingOut) return;
    setLoggingOut(true);
    try {
      await logout();
    } finally {
      setLoggingOut(false);
    }
  };

  const visibleSections = NAV_SECTIONS
    .map((sec) => ({
      ...sec,
      items: sec.items.filter((item) => {
        if (item.permission && !hasPermission(item.permission)) return false;
        if (item.anyPermission && !item.anyPermission.some((permission) => hasPermission(permission))) return false;
        if (item.roles && !hasAnyRole(...item.roles)) return false;
        return true;
      }),
    }))
    .filter((sec) => sec.items.length > 0);

  const filteredSections = visibleSections;
  const queryView = new URLSearchParams(location.search).get('view');

  const toggleSection = (title: string) => {
    setClosedSections((prev) => ({ ...prev, [title]: !prev[title] }));
  };

  const toggleSubmenu = (to: string, currentlyOpen: boolean) => {
    setOpenSubmenus((prev) => ({ ...prev, [to]: !currentlyOpen }));
  };

  useEffect(() => {
    setTooltip(null);
  }, [collapsed, mobile]);

  const showTooltip = (target: HTMLElement, label: string) => {
    if (!collapsed || mobile) return;
    const rect = target.getBoundingClientRect();
    setTooltip({
      label,
      top: rect.top + rect.height / 2,
      left: rect.right + 12,
    });
  };

  const asideClass = [
    'app-sidebar',
    mobile ? 'app-sidebar--mobile' : '',
    mobile && open ? 'app-sidebar--open' : '',
    collapsed && !mobile ? 'app-sidebar--collapsed' : '',
  ]
    .filter(Boolean)
    .join(' ');

  return (
    <>
      {mobile && open && <div className="app-sidebar-backdrop" onClick={onClose} aria-hidden="true" />}
      <aside
        ref={asideRef}
        id="app-sidebar"
        className={asideClass}
        aria-label="Menú principal"
        aria-hidden={mobile && !open ? true : undefined}
        style={mobile ? undefined : { width: collapsed ? 'var(--sidebar-collapsed-width)' : 'var(--sidebar-width)' }}
        onScroll={() => setTooltip(null)}
      >
        <div className="sidebar-inner">
          {/* Marca institucional */}
          <div className="sidebar-brand">
            <span className="sidebar-brand-logo">
              <GraduationCap size={21} />
            </span>
            {(!collapsed || mobile) && (
              <div className="sidebar-brand-text">
                <strong>GESTOR ACADÉMICO <span>VIRTUAL</span></strong>
                <small title={uniName || 'Portal académico'}>{uniName || 'Portal académico'}</small>
              </div>
            )}
            {mobile && (
              <button
                ref={closeButtonRef}
                type="button"
                className="sidebar-mobile-close"
                onClick={() => onCloseRef.current?.()}
                aria-label="Cerrar menú"
              >
                <X size={18} aria-hidden="true" />
              </button>
            )}
          </div>

          <div
            className="sidebar-nav"
            tabIndex={mobile ? 0 : undefined}
            aria-label={mobile ? 'Menú de navegación' : undefined}
          >
            {filteredSections.map((sec) => {
              const isClosed = closedSections[sec.title];
              return (
                <div className="nav-section" key={sec.title}>
                  {!collapsed ? (
                    <button
                      type="button"
                      className="nav-section-title"
                      onClick={() => toggleSection(sec.title)}
                      aria-expanded={!isClosed}
                    >
                      <span>{sec.title}</span>
                      <ChevronDown size={14} className={`nav-chevron${isClosed ? ' closed' : ''}`} />
                    </button>
                  ) : (
                    <div className="nav-section-divider" />
                  )}
                  <nav className={`nav-list${isClosed ? ' is-collapsed' : ''}`}>
                    {sec.items.map((item) => {
                      const hasChildren = Boolean(item.children?.length);
                      const submenuOpen = openSubmenus[item.to] ?? (location.pathname === item.to);
                      const submenuId = `nav-submenu-${item.to.replace(/[^a-zA-Z0-9]/g, '')}`;
                      const closeOnNavigate = mobile ? onClose : undefined;

                      if (!hasChildren) {
                        return (
                          <NavLink
                            key={item.to}
                            to={item.to}
                            aria-label={collapsed && !mobile ? item.label : undefined}
                            title={collapsed && !mobile ? item.label : undefined}
                            onClick={closeOnNavigate}
                            onMouseEnter={(event) => showTooltip(event.currentTarget, item.label)}
                            onMouseLeave={() => setTooltip(null)}
                            onFocus={(event) => showTooltip(event.currentTarget, item.label)}
                            onBlur={() => setTooltip(null)}
                            className={({ isActive }) => `nav-item${isActive ? ' active' : ''}`}
                          >
                            {({ isActive }) => (
                              <>
                                <span className="nav-icon">{item.icon}</span>
                                {(!collapsed || mobile) && <span className="nav-label">{item.label}</span>}
                                {(!collapsed || mobile) && item.badge && (
                                  <span className={`nav-badge${isActive ? ' on-active' : ''}`}>{item.badge}</span>
                                )}
                              </>
                            )}
                          </NavLink>
                        );
                      }

                      return (
                        <div className="nav-item-group" key={item.to}>
                          <div className="nav-item-group__row">
                            <NavLink
                              to={item.to}
                              aria-label={collapsed && !mobile ? item.label : undefined}
                              title={collapsed && !mobile ? item.label : undefined}
                              onClick={closeOnNavigate}
                              onMouseEnter={(event) => showTooltip(event.currentTarget, item.label)}
                              onMouseLeave={() => setTooltip(null)}
                              onFocus={(event) => showTooltip(event.currentTarget, item.label)}
                              onBlur={() => setTooltip(null)}
                              className={({ isActive }) => `nav-item nav-item--parent${isActive ? ' active' : ''}`}
                            >
                              {({ isActive }) => (
                                <>
                                  <span className="nav-icon">{item.icon}</span>
                                  {(!collapsed || mobile) && <span className="nav-label">{item.label}</span>}
                                  {(!collapsed || mobile) && item.badge && (
                                    <span className={`nav-badge${isActive ? ' on-active' : ''}`}>{item.badge}</span>
                                  )}
                                </>
                              )}
                            </NavLink>
                            {(!collapsed || mobile) && (
                              <button
                                type="button"
                                className="nav-item-toggle"
                                onClick={() => toggleSubmenu(item.to, submenuOpen)}
                                aria-expanded={submenuOpen}
                                aria-controls={submenuId}
                                aria-label={submenuOpen ? `Contraer ${item.label}` : `Expandir ${item.label}`}
                              >
                                <ChevronDown size={13} className={`nav-chevron${submenuOpen ? '' : ' closed'}`} />
                              </button>
                            )}
                          </div>

                          {submenuOpen && (!collapsed || mobile) && (
                            <div className="nav-submenu" id={submenuId}>
                              {item.children?.map((child, childIndex) => {
                                const isChildActive = location.pathname === item.to
                                  && (queryView ?? item.children?.[0]?.view) === child.view;
                                const previousGroup = item.children?.[childIndex - 1]?.group;
                                const showGroup = Boolean(child.group) && child.group !== previousGroup;
                                return (
                                  <React.Fragment key={child.view}>
                                    {showGroup && (
                                      <span className="nav-submenu__group">{child.group}</span>
                                    )}
                                    <Link
                                      to={`${item.to}?view=${child.view}`}
                                      onClick={closeOnNavigate}
                                      className={`nav-subitem${isChildActive ? ' active' : ''}`}
                                      aria-current={isChildActive ? 'page' : undefined}
                                    >
                                      {child.icon ? (
                                        <span className="nav-subitem__icon" aria-hidden="true">
                                          {child.icon}
                                        </span>
                                      ) : (
                                        <span className="nav-subitem__dot" aria-hidden="true" />
                                      )}
                                      <span>{child.label}</span>
                                    </Link>
                                  </React.Fragment>
                                );
                              })}
                            </div>
                          )}
                        </div>
                      );
                    })}
                  </nav>
                </div>
              );
            })}
          </div>

          <div className="sidebar-footer">
            <Link
              to="/profile"
              className="sidebar-user-card"
              onClick={mobile ? onClose : undefined}
              title={collapsed && !mobile ? (user?.fullName || 'Mi perfil') : undefined}
            >
              <span className="sidebar-user-avatar" aria-hidden="true">{userInitials}</span>
              {(!collapsed || mobile) && (
                <span className="sidebar-user-meta">
                  <strong>{user?.fullName || user?.username || 'Sesión activa'}</strong>
                  <small>{primaryRoleLabel}</small>
                </span>
              )}
            </Link>
            <button
              type="button"
              className="sidebar-logout"
              onClick={handleLogout}
              disabled={loggingOut}
              aria-label={loggingOut ? 'Cerrando sesión' : 'Cerrar sesión'}
              title={collapsed && !mobile ? 'Cerrar sesión' : undefined}
            >
              <LogOut size={16} aria-hidden="true" />
              <span className="sidebar-logout__label">{loggingOut ? 'Saliendo…' : 'Salir'}</span>
            </button>
          </div>
        </div>

        {!mobile && onToggleCollapse && (
          <button
            type="button"
            className="sidebar-edge-toggle"
            onClick={onToggleCollapse}
            aria-label={collapsed ? 'Expandir menú' : 'Contraer menú'}
            title={collapsed ? 'Expandir menú' : 'Contraer menú'}
          >
            {collapsed ? <ChevronRight size={14} /> : <ChevronLeft size={14} />}
          </button>
        )}
      </aside>

      {tooltip && typeof document !== 'undefined' && createPortal(
        <div
          className="nav-tooltip"
          role="tooltip"
          style={{ top: tooltip.top, left: tooltip.left }}
        >
          {tooltip.label}
        </div>,
        document.body
      )}
    </>
  );
};
