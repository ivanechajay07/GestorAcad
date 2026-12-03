import React, { useState, useEffect, useCallback, useMemo } from 'react';
import { Select } from '../components/ui/Select';
import { useAuth } from '../contexts/AuthContext';
import { useToast } from '../contexts/ToastContext';
import { useConfirm } from '../contexts/ConfirmContext';
import { reportService } from '../services/reportService';
import { userService } from '../services/userService';
import type { UserResponse, UserCreatePayload, UserUpdatePayload } from '../services/userService';
import { Card } from '../components/ui/Card';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { LoadingSpinner } from '../components/ui/LoadingSpinner';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { SectionHeader } from '../components/ui/SectionHeader';
import { FormSummary } from '../components/ui/FormSummary';
import { FormField } from '../components/ui/FormField';
import { PasswordInput } from '../components/ui/PasswordInput';
import { DataTable } from '../components/ui/DataTable';
import type { ActiveFilterChip, DataTableColumn, DataTableSort } from '../components/ui/DataTable';
import { Pagination } from '../components/ui/Pagination';
import { Toolbar } from '../components/ui/Toolbar';
import { ViewToggle } from '../components/ui/ViewToggle';
import { formControlStyle } from '../components/ui/formStyles';
import { parseApiDate } from '../utils/date';
import {
  Users,
  UserPlus,
  RefreshCw,
  Power,
  Mail,
  Building2,
  Pencil,
  Search,
  Download,
  ImagePlus,
  AlertCircle,
  UserRound,
  Phone,
  ShieldCheck,
} from 'lucide-react';
import { PASSWORD_MAX_LENGTH, isPasswordSecure } from '../utils/passwordPolicy';
import { getApiErrorMessage } from '../utils/apiErrors';
import { defaultListViewMode } from '../utils/viewMode';

const inputStyle = formControlStyle;
const EMAIL_PATTERN = /^[^\s@]+@[^\s@]+\.[^\s@]+$/;

const roleLabel = (role: string): string =>
  role
    .replace(/^ROLE_/, '')
    .toLowerCase()
    .replace(/(^|\s)\S/g, (letter) => letter.toUpperCase());

const presenceOf = (u: UserResponse): { label: string; color: string } => {
  if (!u.active || !u.lastSeen) return { label: 'Desconectado', color: 'var(--text-muted)' };
  const lastSeen = parseApiDate(u.lastSeen);
  if (!lastSeen) return { label: 'Desconectado', color: 'var(--text-muted)' };
  const diffMin = (Date.now() - lastSeen.getTime()) / 60000;
  if (diffMin < 2) return { label: 'En línea', color: 'var(--status-up)' };
  if (diffMin < 10) return { label: 'Ausente', color: 'var(--status-warn)' };
  return { label: 'Desconectado', color: 'var(--text-muted)' };
};

export const UsersPage: React.FC = () => {
  const { hasPermission } = useAuth();
  const toast = useToast();
  const canExport = hasPermission('USUARIO_EXPORT');
  const [exporting, setExporting] = useState(false);

  const handleExport = async () => {
    setExporting(true);
    try {
      const filename = await reportService.exportUsers();
      toast.success(`Exportación generada: ${filename}`);
    } catch (err) {
      toast.error(err instanceof Error ? err.message : 'No se pudo generar la exportación');
    } finally {
      setExporting(false);
    }
  };
  const { confirm } = useConfirm();
  const [users, setUsers] = useState<UserResponse[]>([]);
  const [page, setPage] = useState(1);
  const [pageSize, setPageSize] = useState(8);
  const [searchQuery, setSearchQuery] = useState('');
  const [roleFilter, setRoleFilter] = useState('ALL');
  const [statusFilter, setStatusFilter] = useState<'ALL' | 'ACTIVE' | 'INACTIVE'>('ALL');
  const [sort, setSort] = useState<DataTableSort | null>(null);
  const [selectedIds, setSelectedIds] = useState<Set<string | number>>(new Set());
  const [busyUserId, setBusyUserId] = useState<number | null>(null);
  const [bulkBusy, setBulkBusy] = useState(false);
  const [loading, setLoading] = useState(true);
  const [viewMode, setViewMode] = useState<'cards' | 'table'>(defaultListViewMode);
  const [error, setError] = useState<string | null>(null);
  const [showModal, setShowModal] = useState(false);
  const [isSubmitting, setIsSubmitting] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);
  const [formSuccess, setFormSuccess] = useState<string | null>(null);
  const [createAvatarPreview, setCreateAvatarPreview] = useState('');

  const [formData, setFormData] = useState<UserCreatePayload>({
    username: '',
    email: '',
    password: '',
    firstName: '',
    lastName: '',
    phone: '',
    department: '',
    roles: ['ROLE_DOCENTE'],
  });

  const [editOpen, setEditOpen] = useState(false);
  const [editingUser, setEditingUser] = useState<UserResponse | null>(null);
  const [editForm, setEditForm] = useState<UserUpdatePayload>({
    username: '',
    firstName: '',
    lastName: '',
    email: '',
    phone: '',
    department: '',
    roles: ['ROLE_DOCENTE'],
    avatar: '',
    newPassword: '',
  });
  const [editInitialSnapshot, setEditInitialSnapshot] = useState('');
  const [avatarPreview, setAvatarPreview] = useState('');
  const [editError, setEditError] = useState<string | null>(null);
  const [editSubmitting, setEditSubmitting] = useState(false);

  const loadUsers = useCallback(async () => {
    setLoading(true);
    setError(null);
    try {
      const res = await userService.getAllUsers();
      if (res.success) {
        setUsers(res.data);
      }
    } catch (err: unknown) {
      const msg = err instanceof Error ? err.message : 'Error al cargar usuarios desde MySQL';
      setError(msg);
    } finally {
      setLoading(false);
    }
  }, []);

  useEffect(() => {
    loadUsers();
  }, [loadUsers]);

  const filteredUsers = useMemo(() => {
    const query = searchQuery.trim().toLocaleLowerCase();
    const list = users.filter((u) => {
      const matchesSearch =
        !query ||
        u.fullName.toLocaleLowerCase().includes(query) ||
        u.username.toLocaleLowerCase().includes(query) ||
        u.email.toLocaleLowerCase().includes(query) ||
        (u.department ?? '').toLocaleLowerCase().includes(query);
      const matchesRole = roleFilter === 'ALL' || (u.roles ?? []).includes(roleFilter);
      const matchesStatus =
        statusFilter === 'ALL' ||
        (statusFilter === 'ACTIVE' ? u.active : !u.active);
      return matchesSearch && matchesRole && matchesStatus;
    });

    if (!sort) return list;
    const factor = sort.direction === 'asc' ? 1 : -1;
    return [...list].sort((a, b) => {
      if (sort.key === 'active') {
        return ((a.active ? 1 : 0) - (b.active ? 1 : 0)) * factor;
      }
      const getText = (u: UserResponse) => {
        if (sort.key === 'fullName') return u.fullName;
        if (sort.key === 'email') return u.email;
        if (sort.key === 'department') return u.department ?? '';
        if (sort.key === 'role') return (u.roles ?? []).join(', ');
        return '';
      };
      return getText(a).localeCompare(getText(b), 'es', { sensitivity: 'base' }) * factor;
    });
  }, [users, searchQuery, roleFilter, statusFilter, sort]);

  const pagedUsers = useMemo(
    () => filteredUsers.slice((page - 1) * pageSize, page * pageSize),
    [filteredUsers, page, pageSize]
  );

  const activeFilterChips = useMemo<ActiveFilterChip[]>(() => {
    const chips: ActiveFilterChip[] = [];
    if (searchQuery.trim()) {
      chips.push({
        key: 'search',
        label: 'Búsqueda',
        value: searchQuery.trim(),
        onRemove: () => { setSearchQuery(''); setPage(1); },
      });
    }
    if (roleFilter !== 'ALL') {
      chips.push({
        key: 'role',
        label: 'Rol',
        value: roleLabel(roleFilter),
        onRemove: () => { setRoleFilter('ALL'); setPage(1); },
      });
    }
    if (statusFilter !== 'ALL') {
      chips.push({
        key: 'status',
        label: 'Estado',
        value: statusFilter === 'ACTIVE' ? 'Activos' : 'Inactivos',
        onRemove: () => { setStatusFilter('ALL'); setPage(1); },
      });
    }
    return chips;
  }, [searchQuery, roleFilter, statusFilter]);

  const clearAllFilters = () => {
    setSearchQuery('');
    setRoleFilter('ALL');
    setStatusFilter('ALL');
    setPage(1);
  };

  const handleToggleStatus = async (user: UserResponse) => {
    if (user.active) {
      const ok = await confirm({
        title: 'Deshabilitar usuario',
        message: `¿Deshabilitar la cuenta de ${user.fullName}? No podrá iniciar sesión hasta ser habilitada nuevamente.`,
        confirmLabel: 'Deshabilitar',
        variant: 'danger',
      });
      if (!ok) return;
    }
    const previousActive = user.active;
    const nextActive = !previousActive;
    setBusyUserId(user.id);
    try {
      await userService.toggleStatus(user.id, nextActive);
      toast.success(nextActive ? 'Usuario habilitado.' : 'Usuario deshabilitado.', {
        action: {
          label: 'Deshacer',
          onClick: async () => {
            await userService.toggleStatus(user.id, previousActive);
            toast.info(`Estado restaurado para ${user.fullName}.`);
            await loadUsers();
          },
        },
      });
      await loadUsers();
    } catch (err: unknown) {
      toast.error('Error al actualizar estado del usuario: ' + (err instanceof Error ? err.message : ''));
    } finally {
      setBusyUserId(null);
    }
  };

  const handleBulkToggle = async (targetActive: boolean) => {
    const targets = users.filter((u) => selectedIds.has(u.id) && u.active !== targetActive);
    if (targets.length === 0) {
      toast.info(targetActive ? 'Los usuarios seleccionados ya están activos.' : 'Los usuarios seleccionados ya están inactivos.');
      return;
    }
    if (!targetActive) {
      const ok = await confirm({
        title: 'Deshabilitar usuarios seleccionados',
        message: `¿Deshabilitar ${targets.length} cuenta(s) seleccionada(s)?`,
        confirmLabel: 'Deshabilitar',
        variant: 'danger',
      });
      if (!ok) return;
    }
    setBulkBusy(true);
    try {
      await Promise.all(targets.map((u) => userService.toggleStatus(u.id, targetActive)));
      toast.success(`${targets.length} cuenta(s) ${targetActive ? 'habilitada(s)' : 'deshabilitada(s)'}.`);
      setSelectedIds(new Set());
      await loadUsers();
    } catch (err) {
      toast.error(getApiErrorMessage(err, 'No se pudo actualizar el lote seleccionado'));
    } finally {
      setBulkBusy(false);
    }
  };

  const handleCreateUser = async (e: React.FormEvent) => {
    e.preventDefault();
    setFormError(null);
    setFormSuccess(null);
    if (!isPasswordSecure(formData.password)) {
      setFormError('La contraseña debe tener entre 8 y 100 caracteres e incluir mayúscula, minúscula, número y símbolo.');
      return;
    }
    setIsSubmitting(true);
    try {
      const res = await userService.createUser(formData);
      if (res.success) {
        setFormSuccess(`Usuario '${res.data.username}' creado con éxito.`);
        setFormData({
          username: '',
          email: '',
          password: '',
          firstName: '',
          lastName: '',
          phone: '',
          department: '',
          roles: ['ROLE_DOCENTE'],
        });
        setCreateAvatarPreview('');
        await loadUsers();
        setTimeout(() => setShowModal(false), 1200);
      }
    } catch (err: unknown) {
      setFormError(getApiErrorMessage(err, 'Error al crear usuario'));
    } finally {
      setIsSubmitting(false);
    }
  };

  const handleCreateAvatarFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setFormError('El archivo seleccionado debe ser una imagen.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const max = 200;
        const scale = Math.min(1, max / Math.max(img.width, img.height));
        const w = Math.round(img.width * scale);
        const h = Math.round(img.height * scale);
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        ctx.drawImage(img, 0, 0, w, h);
        const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
        setCreateAvatarPreview(dataUrl);
        setFormData((f) => ({ ...f, avatar: dataUrl }));
      };
      img.src = reader.result as string;
    };
    reader.readAsDataURL(file);
  };

  const openEdit = (user: UserResponse) => {
    const initial: UserUpdatePayload = {
      username: user.username,
      firstName: user.firstName,
      lastName: user.lastName,
      email: user.email,
      phone: user.phone ?? '',
      department: user.department ?? '',
      roles: user.roles ?? [],
      avatar: user.avatar ?? '',
      newPassword: '',
    };
    setEditingUser(user);
    setEditForm(initial);
    setEditInitialSnapshot(JSON.stringify(initial));
    setAvatarPreview(user.avatar ?? '');
    setEditError(null);
    setEditOpen(true);
  };

  const handleAvatarFile = (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    if (!file.type.startsWith('image/')) {
      setEditError('El archivo seleccionado debe ser una imagen.');
      return;
    }
    const reader = new FileReader();
    reader.onload = () => {
      const img = new Image();
      img.onload = () => {
        const max = 200;
        const scale = Math.min(1, max / Math.max(img.width, img.height));
        const w = Math.round(img.width * scale);
        const h = Math.round(img.height * scale);
        const canvas = document.createElement('canvas');
        canvas.width = w;
        canvas.height = h;
        const ctx = canvas.getContext('2d');
        if (!ctx) return;
        ctx.drawImage(img, 0, 0, w, h);
        const dataUrl = canvas.toDataURL('image/jpeg', 0.85);
        setAvatarPreview(dataUrl);
        setEditForm((f) => ({ ...f, avatar: dataUrl }));
      };
      img.src = reader.result as string;
    };
    reader.readAsDataURL(file);
  };

  const handleSaveEdit = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!editingUser) return;
    setEditError(null);
    if (editForm.newPassword && !isPasswordSecure(editForm.newPassword)) {
      setEditError('La nueva contraseña debe tener entre 8 y 100 caracteres e incluir mayúscula, minúscula, número y símbolo.');
      return;
    }
    setEditSubmitting(true);
    try {
      const payload: UserUpdatePayload = { ...editForm };
      if (!payload.newPassword || !payload.newPassword.trim()) {
        delete payload.newPassword;
      }
      await userService.updateUser(editingUser.id, payload);
      toast.success('Usuario actualizado correctamente.');
      setEditOpen(false);
      await loadUsers();
    } catch (err) {
      setEditError(getApiErrorMessage(err, 'No se pudo actualizar el usuario'));
    } finally {
      setEditSubmitting(false);
    }
  };

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '24px' }}>
      {/* Encabezado */}
      <PageHeader
        title="Gestión de Usuarios y Seguridad"
        icon={<Users size={26} />}
        accent="var(--primary)"
        breadcrumbs={[{ label: 'Administración y seguridad' }, { label: 'Usuarios del Sistema' }]}
        actions={
          <>
            <Button variant="outline" onClick={loadUsers} leftIcon={<RefreshCw size={16} />} isLoading={loading}>
              Actualizar
            </Button>
            <Button
              variant="primary"
              onClick={() => {
                setCreateAvatarPreview('');
                setFormData((f) => ({ ...f, avatar: '' }));
                setShowModal(true);
              }}
              leftIcon={<UserPlus size={16} />}
            >
              Nuevo Usuario
            </Button>
          </>
        }
        stats={[
          { label: 'Usuarios', value: users.length },
          { label: 'Activos', value: users.filter((u) => u.active).length },
          { label: 'Inactivos', value: users.filter((u) => !u.active).length },
        ]}
      />

      {/* Usuarios */}
      <section>
        <SectionHeader
          compact
          icon={<Users size={18} />}
          eyebrow="Directorio"
          title="Usuarios del sistema"
          description="Cuentas, roles y estado de acceso a la plataforma."
          aside={
            <>
              {canExport && (
                <Button
                  variant="secondary"
                  size="sm"
                  onClick={handleExport}
                  isLoading={exporting}
                  leftIcon={<Download size={15} />}
                >
                  Exportar
                </Button>
              )}
              <ViewToggle value={viewMode} onChange={setViewMode} />
            </>
          }
        />

        <Toolbar>
          <div className="search-box">
            <Search size={16} color="var(--text-muted)" />
            <input
              type="search"
              placeholder="Buscar por nombre, @usuario, correo o área..."
              value={searchQuery}
              onChange={(event) => {
                setSearchQuery(event.target.value);
                setPage(1);
              }}
            />
          </div>

          <Select
            className="field-select"
            aria-label="Filtrar por rol"
            value={roleFilter}
            onChange={(event) => {
              setRoleFilter(event.target.value);
              setPage(1);
            }}
          >
            <option value="ALL">Todos los roles</option>
            <option value="ROLE_UNIVERSIDAD">Universidad</option>
            <option value="ROLE_DOCENTE">Docente</option>
            <option value="ROLE_ESTUDIANTE">Estudiante</option>
          </Select>

          <Select
            className="field-select"
            aria-label="Filtrar por estado"
            value={statusFilter}
            onChange={(event) => {
              setStatusFilter(event.target.value as 'ALL' | 'ACTIVE' | 'INACTIVE');
              setPage(1);
            }}
          >
            <option value="ALL">Todos los estados</option>
            <option value="ACTIVE">Activos</option>
            <option value="INACTIVE">Inactivos</option>
          </Select>
        </Toolbar>

        {loading && viewMode === 'cards' ? (
          <LoadingSpinner message="Consultando usuarios..." />
        ) : error ? (
          <div className="form-error-banner" role="alert">
            <AlertCircle size={16} aria-hidden="true" />
            <span>{error}</span>
          </div>
        ) : (
          <>
            {viewMode === 'cards' ? (
              <div className="stagger user-grid">
                {pagedUsers.map((u) => {
                  const presence = presenceOf(u);
                  return (
                    <Card
                      key={u.id}
                      interactive
                      className="card-fill user-card"
                      style={{ padding: 0 }}
                    >
                      <div
                        className="user-card__body"
                        onClick={() => openEdit(u)}
                        role="button"
                        tabIndex={0}
                        onKeyDown={(event) => {
                          if (event.key === 'Enter' || event.key === ' ') {
                            event.preventDefault();
                            openEdit(u);
                          }
                        }}
                        aria-label={`Editar a ${u.fullName}`}
                      >
                        <div className="user-card__head">
                          <span className="user-card__avatar-wrap">
                            {u.avatar ? (
                              <img src={u.avatar} alt={u.fullName} className="user-card__avatar" />
                            ) : (
                              <span className="user-card__avatar user-card__avatar--initials" aria-hidden="true">
                                {(u.firstName?.[0] || u.username[0] || '?').toUpperCase()}
                              </span>
                            )}
                            <span
                              className="user-card__presence-dot"
                              style={{ background: presence.color }}
                              aria-hidden="true"
                            />
                          </span>
                          <div className="user-card__identity">
                            <h4 title={u.fullName}>{u.fullName}</h4>
                            <span className="user-card__handle">@{u.username}</span>
                          </div>
                          <Badge variant={u.active ? 'success' : 'danger'} dot size="sm">
                            {u.active ? 'Activo' : 'Inactivo'}
                          </Badge>
                        </div>

                        <div className="user-card__meta">
                          <div className="user-card__meta-row">
                            <span className="user-card__meta-icon" aria-hidden="true"><Mail size={14} /></span>
                            <span title={u.email}>{u.email}</span>
                          </div>
                          <div className="user-card__meta-row">
                            <span className="user-card__meta-icon" aria-hidden="true"><Building2 size={14} /></span>
                            <span title={u.department || 'General'}>{u.department || 'General'}</span>
                          </div>
                        </div>

                        <div className="user-card__roles">
                          <span className="user-card__roles-label">Rol</span>
                          {u.roles?.length ? (
                            u.roles.map((r) => (
                              <Badge key={r} variant="role" size="sm">{roleLabel(r)}</Badge>
                            ))
                          ) : (
                            <span className="user-card__roles-empty">Sin rol asignado</span>
                          )}
                        </div>
                      </div>

                      <div className="user-card__footer">
                        <span className="user-card__presence" style={{ color: presence.color }}>
                          <span
                            className="user-card__presence-dot"
                            style={{ background: presence.color }}
                            aria-hidden="true"
                          />
                          {presence.label}
                        </span>
                        <div className="user-card__actions">
                          <Button
                            variant="secondary"
                            size="sm"
                            leftIcon={<Pencil size={14} />}
                            onClick={() => openEdit(u)}
                          >
                            Editar
                          </Button>
                          <Button
                            variant={u.active ? 'ghost' : 'secondary'}
                            size="sm"
                            className={u.active ? 'user-card__toggle user-card__toggle--danger' : 'user-card__toggle'}
                            leftIcon={<Power size={14} />}
                            disabled={busyUserId === u.id}
                            isLoading={busyUserId === u.id}
                            onClick={() => handleToggleStatus(u)}
                          >
                            {u.active ? 'Deshabilitar' : 'Habilitar'}
                          </Button>
                        </div>
                      </div>
                    </Card>
                  );
                })}
                {filteredUsers.length === 0 && (
                  <p style={{ color: 'var(--text-muted)', fontSize: 'var(--text-base)' }}>
                    No se encontraron usuarios con los filtros aplicados.
                  </p>
                )}
              </div>
            ) : (
              <Card>
                <DataTable<UserResponse>
                  rows={pagedUsers}
                  rowKey={(u) => u.id}
                  tableClassName="table--users"
                  loading={loading}
                  sort={sort}
                  onSortChange={setSort}
                  selectable
                  selectedKeys={selectedIds}
                  onToggleRow={(key) => {
                    setSelectedIds((prev) => {
                      const next = new Set(prev);
                      if (next.has(key)) next.delete(key);
                      else next.add(key);
                      return next;
                    });
                  }}
                  onToggleAll={(checked) => {
                    setSelectedIds((prev) => {
                      const next = new Set(prev);
                      pagedUsers.forEach((u) => {
                        if (checked) next.add(u.id);
                        else next.delete(u.id);
                      });
                      return next;
                    });
                  }}
                  onClearSelection={() => setSelectedIds(new Set())}
                  bulkActions={
                    <>
                      <Button
                        size="sm"
                        variant="secondary"
                        disabled={bulkBusy}
                        isLoading={bulkBusy}
                        onClick={() => handleBulkToggle(true)}
                      >
                        Habilitar
                      </Button>
                      <Button
                        size="sm"
                        variant="danger"
                        disabled={bulkBusy}
                        onClick={() => handleBulkToggle(false)}
                      >
                        Deshabilitar
                      </Button>
                    </>
                  }
                  activeFilters={activeFilterChips}
                  onClearAllFilters={clearAllFilters}
                  onRowClick={(u) => openEdit(u)}
                  emptyIcon={<Users size={22} />}
                  emptyTitle={users.length === 0 ? 'Sin usuarios registrados' : 'Sin coincidencias'}
                  emptyDescription={
                    users.length === 0
                      ? 'Crea la primera cuenta institucional desde Nuevo Usuario.'
                      : 'Prueba limpiando o ajustando los filtros activos.'
                  }
                  emptyAction={
                    activeFilterChips.length > 0 ? (
                      <Button size="sm" variant="ghost" onClick={clearAllFilters}>
                        Limpiar filtros
                      </Button>
                    ) : undefined
                  }
                  columns={[
                    {
                      key: 'fullName',
                      label: 'Usuario',
                      width: '27%',
                      sortable: true,
                      cellClassName: 'cell-strong',
                      render: (u) => (
                        <div className="table-person">
                          <span className="table-avatar" aria-hidden="true">
                            {u.avatar
                              ? <img src={u.avatar} alt="" />
                              : (u.firstName?.[0] ?? u.username?.[0] ?? '')}
                          </span>
                          <div className="table-person__copy">
                            <span title={u.fullName}>{u.fullName}</span>
                            <small className="cell-mono">@{u.username}</small>
                          </div>
                        </div>
                      ),
                    },
                    {
                      key: 'email',
                      label: 'Correo',
                      width: '23%',
                      sortable: true,
                      render: (u) => u.email,
                    },
                    {
                      key: 'department',
                      label: 'Departamento',
                      width: '18%',
                      sortable: true,
                      render: (u) => u.department || 'General',
                    },
                    {
                      key: 'role',
                      label: 'Rol',
                      width: '12%',
                      sortable: true,
                      render: (u) => (
                        <div style={{ display: 'flex', flexWrap: 'wrap', gap: '4px' }}>
                          {u.roles?.map((r) => (
                            <Badge key={r} variant="role" size="sm">
                              {roleLabel(r)}
                            </Badge>
                          ))}
                        </div>
                      ),
                    },
                    {
                      key: 'active',
                      label: 'Estado',
                      width: '10%',
                      sortable: true,
                      render: (u) => (
                        <Badge variant={u.active ? 'success' : 'danger'} size="sm" dot>
                          {u.active ? 'Activo' : 'Inactivo'}
                        </Badge>
                      ),
                    },
                    {
                      key: 'actions',
                      label: 'Acciones',
                      width: '10%',
                      align: 'center',
                      render: (u) => (
                        <div className="action-group">
                          <button
                            type="button"
                            className="action-btn primary"
                            title="Editar"
                            aria-label={`Editar ${u.fullName}`}
                            onClick={() => openEdit(u)}
                          >
                            <Pencil size={15} />
                          </button>
                          <button
                            type="button"
                            className="action-btn warn"
                            title={u.active ? 'Deshabilitar' : 'Habilitar'}
                            aria-label={`${u.active ? 'Deshabilitar' : 'Habilitar'} ${u.fullName}`}
                            disabled={busyUserId === u.id}
                            onClick={() => handleToggleStatus(u)}
                          >
                            <Power size={15} />
                          </button>
                        </div>
                      ),
                    },
                  ] as DataTableColumn<UserResponse>[]}
                />
              </Card>
            )}
            <Pagination
              page={page}
              pageSize={pageSize}
              total={filteredUsers.length}
              onChange={setPage}
              onPageSizeChange={setPageSize}
              itemLabel="usuarios"
            />
          </>
        )}
      </section>

      {/* Modal para Crear Usuario */}
      {showModal && (
        <Modal
          title="Registrar Nuevo Usuario"
          subtitle="Cree una cuenta institucional y asigne su rol."
          icon={<UserPlus size={20} />}
          maxWidth="640px"
          isDirty={Boolean(
            formData.firstName.trim() ||
            formData.lastName.trim() ||
            formData.username.trim() ||
            formData.email.trim() ||
            formData.password
          )}
          onClose={() => setShowModal(false)}
        >
            {formError && (
              <div className="form-error-banner" role="alert">
                <AlertCircle size={16} aria-hidden="true" />
                <span>{formError}</span>
              </div>
            )}
            {formSuccess && (
              <div style={{ padding: '10px 12px', borderRadius: '10px', backgroundColor: 'var(--status-up-bg)', color: 'var(--status-up-text)', fontSize: 'var(--text-sm)', fontWeight: 600, marginBottom: '14px' }}>
                {formSuccess}
              </div>
            )}

            <form onSubmit={handleCreateUser} className="modal-form">
              <FormSummary
                icon={<Users size={18} />}
                title={`${formData.firstName} ${formData.lastName}`.trim() || 'Nuevo usuario'}
                subtitle={formData.username ? `@${formData.username} · ${formData.email || 'Sin correo'}` : 'Cuenta institucional'}
                meta={[roleLabel(formData.roles[0] ?? 'ROLE_DOCENTE'), formData.department || 'Sin departamento']}
                progress={Math.round(([formData.firstName, formData.lastName, formData.username, formData.email, formData.password].filter((value) => String(value ?? '').trim()).length / 5) * 100)}
                progressLabel="5 campos clave"
              />
              <div className="form-section">Datos personales</div>
              {/* Foto de perfil */}
              <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
                {createAvatarPreview ? (
                  <img src={createAvatarPreview} alt="avatar" style={{ width: 64, height: 64, borderRadius: '50%', objectFit: 'cover', border: '2px solid var(--border-light)' }} />
                ) : (
                  <span className="icon-tile" style={{ width: 64, height: 64, borderRadius: '50%', background: 'var(--primary-glow)', color: 'var(--primary)' }}>
                    <ImagePlus size={22} />
                  </span>
                )}
                <div style={{ display: 'flex', flexDirection: 'column', gap: '6px' }}>
                  <label className="ghost-btn" style={{ cursor: 'pointer' }}>
                    <ImagePlus size={15} /> Subir imagen
                    <input type="file" accept="image/*" onChange={handleCreateAvatarFile} style={{ display: 'none' }} />
                  </label>
                  {createAvatarPreview && (
                    <button
                      type="button"
                      className="link-action"
                      style={{ color: 'var(--status-down-text)' }}
                      onClick={() => { setCreateAvatarPreview(''); setFormData((f) => ({ ...f, avatar: '' })); }}
                    >
                      Quitar imagen
                    </button>
                  )}
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(220px, 100%), 1fr))', gap: '12px' }}>
                <FormField label="Nombre" htmlFor="create-user-first-name" icon={<UserRound size={13} />} required valid={formData.firstName.trim().length >= 2}>
                  <input id="create-user-first-name" style={inputStyle} required value={formData.firstName} onChange={(e) => setFormData({ ...formData, firstName: e.target.value })} />
                </FormField>
                <FormField label="Apellido" htmlFor="create-user-last-name" icon={<UserRound size={13} />} required valid={formData.lastName.trim().length >= 2}>
                  <input id="create-user-last-name" style={inputStyle} required value={formData.lastName} onChange={(e) => setFormData({ ...formData, lastName: e.target.value })} />
                </FormField>
                <FormField label="Departamento / Facultad" htmlFor="create-user-department" icon={<Building2 size={13} />} optional>
                  <input id="create-user-department" style={inputStyle} placeholder="ej. Facultad de Ciencias" value={formData.department} onChange={(e) => setFormData({ ...formData, department: e.target.value })} />
                </FormField>
              </div>

              <div className="form-section">Acceso y seguridad</div>
              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(220px, 100%), 1fr))', gap: '12px' }}>
                <FormField label="Nombre de usuario" htmlFor="create-user-username" icon={<UserRound size={13} />} required valid={formData.username.trim().length >= 3}>
                  <input id="create-user-username" style={inputStyle} required placeholder="ej. maria.gonzalez" value={formData.username} onChange={(e) => setFormData({ ...formData, username: e.target.value })} />
                </FormField>
                <FormField label="Correo institucional" htmlFor="create-user-email" icon={<Mail size={13} />} required valid={EMAIL_PATTERN.test(formData.email.trim())}>
                  <input id="create-user-email" style={inputStyle} type="email" required placeholder="ej. maria.gonzalez@gestoracad.edu" value={formData.email} onChange={(e) => setFormData({ ...formData, email: e.target.value })} />
                </FormField>
                <FormField label="Contraseña" htmlFor="create-user-password" icon={<ShieldCheck size={13} />} required valid={isPasswordSecure(formData.password)}>
                  <PasswordInput
                    id="create-user-password"
                    required
                    minLength={8}
                    maxLength={PASSWORD_MAX_LENGTH}
                    placeholder="Mínimo 8 caracteres"
                    value={formData.password}
                    showRules
                    onChange={(e) => setFormData({ ...formData, password: e.target.value })}
                  />
                </FormField>
                <FormField label="Rol institucional" htmlFor="create-user-role" icon={<ShieldCheck size={13} />} required>
                  <Select id="create-user-role" style={inputStyle} value={formData.roles[0]} onChange={(e) => setFormData({ ...formData, roles: [e.target.value] })}>
                    <option value="ROLE_UNIVERSIDAD">UNIVERSIDAD (Administración Central)</option>
                    <option value="ROLE_DOCENTE">DOCENTE (Cuerpo Académico)</option>
                    <option value="ROLE_ESTUDIANTE">ESTUDIANTE (Comunidad Universitaria)</option>
                  </Select>
                </FormField>
              </div>
              <div className="modal-form-footer">
                <Button type="button" variant="secondary" onClick={() => setShowModal(false)}>
                  Cancelar
                </Button>
                <Button type="submit" variant="primary" isLoading={isSubmitting}>
                  Guardar Usuario
                </Button>
              </div>
            </form>
        </Modal>
      )}
      {/* Modal Editar Usuario */}
      {editOpen && editingUser && (
        <Modal
          title="Editar Usuario"
          subtitle="Actualice los datos, el rol, la foto y opcionalmente la contraseña."
          icon={<Pencil size={20} />}
          maxWidth="560px"
          isDirty={editInitialSnapshot !== '' && JSON.stringify(editForm) !== editInitialSnapshot}
          onClose={() => setEditOpen(false)}
        >
            {editError && (
              <div className="form-error-banner" role="alert">
                <AlertCircle size={16} aria-hidden="true" />
                <span>{editError}</span>
              </div>
            )}

            <form onSubmit={handleSaveEdit} className="modal-form">
              <FormSummary
                icon={<Users size={18} />}
                title={`${editForm.firstName} ${editForm.lastName}`.trim() || editingUser.fullName}
                subtitle={`@${editForm.username} · ${editForm.email || 'Sin correo'}`}
                meta={[roleLabel(editForm.roles[0] ?? 'ROLE_DOCENTE'), editForm.department || 'Sin departamento']}
                progress={Math.round(([editForm.firstName, editForm.lastName, editForm.username, editForm.email].filter((value) => String(value ?? '').trim()).length / 4) * 100)}
                progressLabel="4 campos clave"
              />
              <div className="form-section">Datos personales</div>
              <div style={{ display: 'flex', alignItems: 'center', gap: '16px' }}>
                {avatarPreview ? (
                  <img src={avatarPreview} alt="avatar" style={{ width: 72, height: 72, borderRadius: '50%', objectFit: 'cover', border: '2px solid var(--border-light)' }} />
                ) : (
                  <span className="icon-tile" style={{ width: 72, height: 72, borderRadius: '50%', background: 'var(--primary-glow)', color: 'var(--primary)', fontSize: '1.4rem' }}>
                    {editForm.firstName?.[0] || editingUser.username[0].toUpperCase()}
                  </span>
                )}
                <div style={{ display: 'flex', flexDirection: 'column', gap: '8px' }}>
                  <label className="ghost-btn" style={{ cursor: 'pointer' }}>
                    <ImagePlus size={15} /> Subir imagen
                    <input type="file" accept="image/*" onChange={handleAvatarFile} style={{ display: 'none' }} />
                  </label>
                  {avatarPreview && (
                    <button
                      type="button"
                      className="link-action"
                      style={{ color: 'var(--status-down-text)' }}
                      onClick={() => { setAvatarPreview(''); setEditForm((f) => ({ ...f, avatar: '' })); }}
                    >
                      Quitar imagen
                    </button>
                  )}
                </div>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(180px, 100%), 1fr))', gap: '12px' }}>
                <FormField label="Nombre" htmlFor="edit-user-first-name" icon={<UserRound size={13} />} required valid={editForm.firstName.trim().length >= 2}>
                  <input id="edit-user-first-name" style={inputStyle} required value={editForm.firstName} onChange={(e) => setEditForm((f) => ({ ...f, firstName: e.target.value }))} />
                </FormField>
                <FormField label="Apellido" htmlFor="edit-user-last-name" icon={<UserRound size={13} />} required valid={editForm.lastName.trim().length >= 2}>
                  <input id="edit-user-last-name" style={inputStyle} required value={editForm.lastName} onChange={(e) => setEditForm((f) => ({ ...f, lastName: e.target.value }))} />
                </FormField>
              </div>

              <div style={{ display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(min(180px, 100%), 1fr))', gap: '12px' }}>
                <FormField label="Teléfono" htmlFor="edit-user-phone" icon={<Phone size={13} />} optional>
                  <input id="edit-user-phone" style={inputStyle} value={editForm.phone ?? ''} onChange={(e) => setEditForm((f) => ({ ...f, phone: e.target.value }))} />
                </FormField>
                <FormField label="Departamento / Facultad" htmlFor="edit-user-department" icon={<Building2 size={13} />} optional>
                  <input id="edit-user-department" style={inputStyle} value={editForm.department ?? ''} onChange={(e) => setEditForm((f) => ({ ...f, department: e.target.value }))} />
                </FormField>
              </div>

              <div className="form-section">Acceso y seguridad</div>
              <FormField label="Nombre de usuario" htmlFor="edit-user-username" icon={<UserRound size={13} />} required valid={editForm.username.trim().length >= 3}>
                <input id="edit-user-username" style={inputStyle} required value={editForm.username} onChange={(e) => setEditForm((f) => ({ ...f, username: e.target.value }))} />
              </FormField>

              <FormField label="Correo institucional" htmlFor="edit-user-email" icon={<Mail size={13} />} required valid={EMAIL_PATTERN.test(editForm.email.trim())}>
                <input id="edit-user-email" style={inputStyle} type="email" required value={editForm.email} onChange={(e) => setEditForm((f) => ({ ...f, email: e.target.value }))} />
              </FormField>

              <FormField label="Rol institucional" htmlFor="edit-user-role" icon={<ShieldCheck size={13} />} required>
                <Select id="edit-user-role" style={inputStyle} value={editForm.roles[0]} onChange={(e) => setEditForm((f) => ({ ...f, roles: [e.target.value] }))}>
                  <option value="ROLE_UNIVERSIDAD">UNIVERSIDAD (Administración Central)</option>
                  <option value="ROLE_DOCENTE">DOCENTE (Cuerpo Académico)</option>
                  <option value="ROLE_ESTUDIANTE">ESTUDIANTE (Comunidad Universitaria)</option>
                </Select>
              </FormField>

              <FormField label="Nueva contraseña" htmlFor="edit-user-new-password" icon={<ShieldCheck size={13} />} optional valid={Boolean(editForm.newPassword && isPasswordSecure(editForm.newPassword))}>
                <PasswordInput
                  id="edit-user-new-password"
                  minLength={8}
                  maxLength={PASSWORD_MAX_LENGTH}
                  placeholder="Dejar vacío para no cambiar"
                  value={editForm.newPassword ?? ''}
                  showRules={Boolean(editForm.newPassword)}
                  onChange={(e) => setEditForm((f) => ({ ...f, newPassword: e.target.value }))}
                />
              </FormField>

              <div className="modal-form-footer">
                <Button type="button" variant="secondary" onClick={() => setEditOpen(false)}>Cancelar</Button>
                <Button type="submit" variant="primary" isLoading={editSubmitting}>Guardar cambios</Button>
              </div>
            </form>
        </Modal>
      )}
    </div>
  );
};
