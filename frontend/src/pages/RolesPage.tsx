import React, { useCallback, useEffect, useMemo, useRef, useState } from 'react';
import { Select } from '../components/ui/Select';
import { roleService } from '../services/roleService';
import type { PermissionData, RoleData } from '../services/roleService';
import { Badge } from '../components/ui/Badge';
import { Button } from '../components/ui/Button';
import { Card } from '../components/ui/Card';
import {
  DataTable,
  type ActiveFilterChip,
  type DataTableColumn,
  type DataTableSort,
} from '../components/ui/DataTable';
import { FormField } from '../components/ui/FormField';
import { Modal } from '../components/ui/Modal';
import { PageHeader } from '../components/ui/PageHeader';
import { FormSummary } from '../components/ui/FormSummary';
import { Pagination } from '../components/ui/Pagination';
import { Toolbar } from '../components/ui/Toolbar';
import { RoleDetailPanel } from '../components/roles/RoleDetailPanel';
import { PermissionPicker } from '../components/roles/PermissionPicker';
import { useToast } from '../contexts/ToastContext';
import { useConfirm } from '../contexts/ConfirmContext';
import { useAuth } from '../contexts/AuthContext';
import {
  AlertCircle,
  Copy,
  Eye,
  FileText,
  Key,
  Layers,
  Pencil,
  Plus,
  RefreshCw,
  Search,
  ShieldCheck,
  Trash2,
  Users,
  X,
} from 'lucide-react';
import {
  formatModuleName,
  formatPermissionAction,
  formatPermissionName,
  formatRoleName,
  groupPermissionsByModule,
  isProtectedRole,
  normalizeText,
  pluralize,
  roleInitials,
} from '../utils/roleFormatters';
import { getApiErrorMessage, getApiFieldErrors } from '../utils/apiErrors';

type TabKey = 'roles' | 'permisos';

const ROLE_FORM_STEPS = [
  { title: 'Identidad', description: 'Nombre y descripción' },
  { title: 'Permisos', description: 'Selección por módulo' },
  { title: 'Confirmación', description: 'Resumen del rol' },
];

const PERMISSION_ACTIONS = [
  { value: 'VIEW', label: 'Consultar' },
  { value: 'CREATE', label: 'Registrar' },
  { value: 'EDIT', label: 'Editar' },
  { value: 'DELETE', label: 'Eliminar' },
  { value: 'EXPORT', label: 'Exportar' },
  { value: 'IMPORT', label: 'Importar' },
  { value: 'ASSIGN', label: 'Asignar' },
  { value: 'CLOSE', label: 'Cerrar' },
];

const errMsg = (err: unknown, fallback: string): string => getApiErrorMessage(err, fallback);

/** Campo del DTO -> paso del asistente, para saltar al primer error del servidor. */
const ROLE_FIELD_STEPS: Record<string, number> = { name: 0, description: 0 };

/**
 * Módulo de roles y permisos.
 * <p>
 * Presenta el catálogo en dos pestañas —roles y permisos— con búsqueda,
 * ordenamiento, detalle lateral y formularios guiados. Toda la interfaz está en
 * español: los códigos técnicos (`ROLE_*`, `MODULO_ACCION`) solo aparecen como
 * referencia secundaria.
 */
export const RolesPage: React.FC = () => {
  const toast = useToast();
  const { confirm } = useConfirm();
  const { hasPermission } = useAuth();

  const [roles, setRoles] = useState<RoleData[]>([]);
  const [permissions, setPermissions] = useState<PermissionData[]>([]);
  const [loading, setLoading] = useState(true);
  const [activeTab, setActiveTab] = useState<TabKey>('roles');

  const [roleQuery, setRoleQuery] = useState('');
  const [roleSort, setRoleSort] = useState<DataTableSort | null>({ key: 'name', direction: 'asc' });
  const [detailRole, setDetailRole] = useState<RoleData | null>(null);

  const [permQuery, setPermQuery] = useState('');
  const [moduleFilter, setModuleFilter] = useState('ALL');
  const [permSort, setPermSort] = useState<DataTableSort | null>({ key: 'name', direction: 'asc' });
  const [page, setPage] = useState(1);
  const [permPageSize, setPermPageSize] = useState(10);

  const [roleModalOpen, setRoleModalOpen] = useState(false);
  const [roleStep, setRoleStep] = useState(0);
  const [editingRole, setEditingRole] = useState<RoleData | null>(null);
  const [form, setForm] = useState({ name: '', description: '' });
  const [selectedPermIds, setSelectedPermIds] = useState<Set<number>>(new Set());
  const [roleSnapshot, setRoleSnapshot] = useState({ name: '', description: '', perms: '' });
  const roleFormRef = useRef<HTMLFormElement>(null);
  const roleStepRef = useRef<HTMLDivElement>(null);
  const [formError, setFormError] = useState<string | null>(null);
  const [formFieldErrors, setFormFieldErrors] = useState<Record<string, string>>({});
  const [submitting, setSubmitting] = useState(false);

  const [permModalOpen, setPermModalOpen] = useState(false);
  const [editingPermission, setEditingPermission] = useState<PermissionData | null>(null);
  const [permForm, setPermForm] = useState({ name: '', module: '', action: 'VIEW', description: '' });
  const [permSnapshot, setPermSnapshot] = useState({ module: '', action: 'VIEW', description: '' });
  const [permFormError, setPermFormError] = useState<string | null>(null);
  const [permSubmitting, setPermSubmitting] = useState(false);

  const canCreate = hasPermission('ROL_CREATE');
  const canEdit = hasPermission('ROL_EDIT');
  const canDelete = hasPermission('ROL_DELETE');

  const fetchData = useCallback(async () => {
    try {
      const [rolesRes, permRes] = await Promise.all([
        roleService.getAllRoles(),
        roleService.getAllPermissions(),
      ]);
      if (rolesRes.success) setRoles(rolesRes.data);
      if (permRes.success) setPermissions(permRes.data);
    } catch (err: unknown) {
      toast.error('No se pudieron cargar los roles y permisos. Revisa tu conexión e inténtalo de nuevo.');
      console.error('Error al cargar roles y permisos', err);
    } finally {
      setLoading(false);
    }
  }, [toast]);

  const reload = useCallback(async () => {
    setLoading(true);
    await fetchData();
  }, [fetchData]);

  useEffect(() => {
    void fetchData();
  }, [fetchData]);

  const modules = useMemo(() => groupPermissionsByModule(permissions), [permissions]);

  const totalAssignments = useMemo(
    () => roles.reduce((total, role) => total + (role.usuarios ?? 0), 0),
    [roles]
  );

  const permissionUsage = useMemo(() => {
    const usage = new Map<number, number>();
    roles.forEach((role) => {
      (role.permissions ?? []).forEach((permission) => {
        usage.set(permission.id, (usage.get(permission.id) ?? 0) + 1);
      });
    });
    return usage;
  }, [roles]);

  const filteredRoles = useMemo(() => {
    const term = normalizeText(roleQuery);
    const matches = roles.filter((role) => {
      if (!term) return true;
      return [formatRoleName(role.name), role.name, role.description]
        .some((value) => normalizeText(value ?? '').includes(term));
    });

    const activeSort = roleSort ?? { key: 'name', direction: 'asc' };
    const factor = activeSort.direction === 'asc' ? 1 : -1;
    return [...matches].sort((a, b) => {
      const byName = formatRoleName(a.name).localeCompare(formatRoleName(b.name), 'es');
      if (activeSort.key === 'permissions') {
        return (((a.permissions?.length ?? 0) - (b.permissions?.length ?? 0)) * factor) || byName;
      }
      if (activeSort.key === 'users') {
        return (((a.usuarios ?? 0) - (b.usuarios ?? 0)) * factor) || byName;
      }
      if (activeSort.key === 'description') {
        return ((a.description ?? '').localeCompare(b.description ?? '', 'es') * factor) || byName;
      }
      return byName * factor;
    });
  }, [roles, roleQuery, roleSort]);

  const filteredPermissions = useMemo(() => {
    const term = normalizeText(permQuery);
    const matches = permissions.filter((permission) => {
      if (moduleFilter !== 'ALL' && permission.module !== moduleFilter) return false;
      if (!term) return true;
      return [permission.name, formatPermissionName(permission.name), permission.description, formatModuleName(permission.module)]
        .some((value) => normalizeText(value ?? '').includes(term));
    });
    const activePermSort = permSort ?? { key: 'name', direction: 'asc' };
    const factor = activePermSort.direction === 'asc' ? 1 : -1;
    return [...matches].sort((a, b) => {
      if (activePermSort.key === 'module') {
        return formatModuleName(a.module).localeCompare(formatModuleName(b.module), 'es') * factor;
      }
      if (activePermSort.key === 'usage') {
        return ((permissionUsage.get(a.id) ?? 0) - (permissionUsage.get(b.id) ?? 0)) * factor;
      }
      if (activePermSort.key === 'description') {
        return a.description.localeCompare(b.description, 'es') * factor;
      }
      return formatPermissionName(a.name).localeCompare(formatPermissionName(b.name), 'es') * factor;
    });
  }, [permissions, moduleFilter, permQuery, permSort, permissionUsage]);

  const totalPages = Math.max(1, Math.ceil(filteredPermissions.length / permPageSize));
  const safePage = Math.min(page, totalPages);
  const pagePermissions = filteredPermissions.slice((safePage - 1) * permPageSize, safePage * permPageSize);

  const roleFilters = useMemo<ActiveFilterChip[]>(() => {
    if (!roleQuery.trim()) return [];
    return [
      {
        key: 'roleQuery',
        label: 'Búsqueda',
        value: roleQuery.trim(),
        onRemove: () => setRoleQuery(''),
      },
    ];
  }, [roleQuery]);

  const permFilters = useMemo<ActiveFilterChip[]>(() => {
    const chips: ActiveFilterChip[] = [];
    if (permQuery.trim()) {
      chips.push({
        key: 'permQuery',
        label: 'Búsqueda',
        value: permQuery.trim(),
        onRemove: () => {
          setPermQuery('');
          setPage(1);
        },
      });
    }
    if (moduleFilter !== 'ALL') {
      chips.push({
        key: 'moduleFilter',
        label: 'Módulo',
        value: formatModuleName(moduleFilter),
        onRemove: () => {
          setModuleFilter('ALL');
          setPage(1);
        },
      });
    }
    return chips;
  }, [permQuery, moduleFilter]);

  const roleModalDirty = roleModalOpen && (
    form.name !== roleSnapshot.name
    || form.description !== roleSnapshot.description
    || serializePerms(selectedPermIds) !== roleSnapshot.perms
  );

  const permModalDirty = permModalOpen && (
    permForm.module !== permSnapshot.module
    || permForm.action !== permSnapshot.action
    || permForm.description !== permSnapshot.description
  );

  /* ------------------------------ Roles ------------------------------ */
  const focusRoleStep = () => {
    window.setTimeout(() => {
      roleStepRef.current?.focus({ preventScroll: true });
      roleStepRef.current?.scrollTo({ top: 0 });
    }, 0);
  };

  const validateRoleStep = (step: number): Record<string, string> => {
    const errors: Record<string, string> = {};
    if (step !== 0) return errors;

    const name = form.name.trim();
    const description = form.description.trim();

    if (!name) errors.name = 'El nombre del rol es obligatorio.';
    else if (name.replace(/^ROLE_/i, '').length < 3) errors.name = 'El nombre debe tener al menos 3 caracteres.';
    else if (name.length > 50) errors.name = 'El nombre no puede exceder 50 caracteres.';
    else if (!/[\p{L}\p{N}]/u.test(name)) errors.name = 'El nombre debe incluir al menos una letra o número.';

    if (!description) errors.description = 'La descripción del rol es obligatoria.';
    else if (description.length > 255) errors.description = 'La descripción no puede exceder 255 caracteres.';

    return errors;
  };

  const goRoleStep = (target: number) => {
    const next = Math.max(0, Math.min(ROLE_FORM_STEPS.length - 1, target));
    if (next > roleStep) {
      for (let step = roleStep; step < next; step += 1) {
        const errors = validateRoleStep(step);
        if (Object.keys(errors).length > 0) {
          setRoleStep(step);
          setFormFieldErrors(errors);
          setFormError(Object.values(errors)[0]);
          focusRoleStep();
          return;
        }
      }
    }
    setFormFieldErrors({});
    setFormError(null);
    setRoleStep(next);
    focusRoleStep();
  };

  function serializePerms(ids: Iterable<number>): string {
    return Array.from(ids).sort((a, b) => a - b).join(',');
  }

  const openCreate = () => {
    setEditingRole(null);
    setForm({ name: '', description: '' });
    setSelectedPermIds(new Set());
    setRoleSnapshot({ name: '', description: '', perms: '' });
    setFormError(null);
    setFormFieldErrors({});
    setRoleStep(0);
    setRoleModalOpen(true);
  };

  const openEdit = (role: RoleData) => {
    const name = role.name.replace(/^ROLE_/, '');
    const permIds = (role.permissions ?? []).map((permission) => permission.id);
    setDetailRole(null);
    setEditingRole(role);
    setForm({ name, description: role.description });
    setSelectedPermIds(new Set(permIds));
    setRoleSnapshot({ name, description: role.description, perms: serializePerms(permIds) });
    setFormError(null);
    setFormFieldErrors({});
    setRoleStep(0);
    setRoleModalOpen(true);
  };

  const openDuplicate = (role: RoleData) => {
    const base = role.name.replace(/^ROLE_/, '');
    const name = `${base}_COPIA`;
    const description = `Copia de ${formatRoleName(role.name)}`;
    const permIds = (role.permissions ?? []).map((permission) => permission.id);
    setEditingRole(null);
    setForm({ name, description });
    setSelectedPermIds(new Set(permIds));
    setRoleSnapshot({ name, description, perms: serializePerms(permIds) });
    setFormError(null);
    setFormFieldErrors({});
    setRoleStep(0);
    setRoleModalOpen(true);
    toast.info('Se precargó una copia. Ajusta el nombre antes de guardar.');
  };

  const togglePermission = (id: number) => {
    setSelectedPermIds((current) => {
      const next = new Set(current);
      if (next.has(id)) next.delete(id);
      else next.add(id);
      return next;
    });
  };

  const toggleModule = (module: string) => {
    const ids = permissions.filter((permission) => permission.module === module).map((permission) => permission.id);
    const allSelected = ids.length > 0 && ids.every((id) => selectedPermIds.has(id));
    setSelectedPermIds((current) => {
      const next = new Set(current);
      ids.forEach((id) => (allSelected ? next.delete(id) : next.add(id)));
      return next;
    });
  };

  const handleSave = async (event: React.FormEvent) => {
    event.preventDefault();
    if (roleStep < ROLE_FORM_STEPS.length - 1) {
      goRoleStep(roleStep + 1);
      return;
    }
    for (let step = 0; step < ROLE_FORM_STEPS.length; step += 1) {
      const errors = validateRoleStep(step);
      if (Object.keys(errors).length > 0) {
        setRoleStep(step);
        setFormFieldErrors(errors);
        setFormError(Object.values(errors)[0]);
        focusRoleStep();
        return;
      }
    }
    setSubmitting(true);
    setFormError(null);
    setFormFieldErrors({});
    const payload = {
      name: form.name,
      description: form.description,
      permissionIds: Array.from(selectedPermIds),
    };

    try {
      if (editingRole) {
        await roleService.updateRole(editingRole.id, payload);
        toast.success(`Se actualizó el rol «${formatRoleName(form.name)}».`);
      } else {
        await roleService.createRole(payload);
        toast.success(`Se creó el rol «${formatRoleName(form.name)}».`);
      }
      setRoleModalOpen(false);
      await fetchData();
    } catch (err) {
      const apiErrors = getApiFieldErrors(err);
      setFormFieldErrors(apiErrors);
      const apiStep = Object.keys(apiErrors).reduce<number | null>((min, field) => {
        const step = ROLE_FIELD_STEPS[field];
        if (step == null) return min;
        return min == null ? step : Math.min(min, step);
      }, null);
      if (apiStep != null) {
        setRoleStep(apiStep);
        focusRoleStep();
      }
      setFormError(errMsg(err, 'No se pudo guardar el rol. Verifica los datos e inténtalo otra vez.'));
    } finally {
      setSubmitting(false);
    }
  };

  const handleDelete = async (role: RoleData) => {
    if (isProtectedRole(role.name)) {
      toast.warning('El rol base del sistema no se puede eliminar.');
      return;
    }
    if ((role.usuarios ?? 0) > 0) {
      toast.warning(
        `No puedes eliminar «${formatRoleName(role.name)}»: tiene ${pluralize(role.usuarios, 'usuario asignado', 'usuarios asignados')}.`
      );
      return;
    }

    const ok = await confirm({
      title: 'Eliminar rol',
      message: `¿Eliminar el rol «${formatRoleName(role.name)}»? Esta acción no se puede deshacer.`,
      confirmLabel: 'Sí, eliminar',
      cancelLabel: 'Cancelar',
      variant: 'danger',
    });
    if (!ok) return;

    try {
      await roleService.deleteRole(role.id);
      toast.success(`Se eliminó el rol «${formatRoleName(role.name)}».`);
      setDetailRole(null);
      await fetchData();
    } catch (err) {
      toast.error(errMsg(err, 'No se pudo eliminar el rol.'));
    }
  };

  /* --------------------------- Permisos --------------------------- */
  const openCreatePerm = () => {
    const defaultModule = modules[0]?.module ?? 'SISTEMA';
    setEditingPermission(null);
    setPermForm({
      name: '',
      module: defaultModule,
      action: 'VIEW',
      description: '',
    });
    setPermSnapshot({ module: defaultModule, action: 'VIEW', description: '' });
    setPermFormError(null);
    setPermModalOpen(true);
  };

  const openEditPerm = (permission: PermissionData) => {
    const separator = permission.name.lastIndexOf('_');
    const action = separator > 0 ? permission.name.slice(separator + 1) : 'VIEW';
    setEditingPermission(permission);
    setPermForm({
      name: permission.name,
      module: permission.module,
      action,
      description: permission.description,
    });
    setPermSnapshot({ module: permission.module, action, description: permission.description });
    setPermFormError(null);
    setPermModalOpen(true);
  };

  const handleSavePerm = async (event: React.FormEvent) => {
    event.preventDefault();
    setPermSubmitting(true);
    setPermFormError(null);
    const payload = {
      // El nombre técnico es la autoridad usada por @PreAuthorize; al editar
      // se conserva para no renombrar permisos existentes por accidente.
      name: editingPermission ? editingPermission.name : `${permForm.module}_${permForm.action}`,
      module: permForm.module,
      description: permForm.description,
    };
    try {
      if (editingPermission) {
        await roleService.updatePermission(editingPermission.id, payload);
        toast.success(`Se actualizó el permiso «${formatPermissionName(payload.name)}».`);
      } else {
        await roleService.createPermission(payload);
        toast.success(`Se creó el permiso «${formatPermissionName(payload.name)}».`);
      }
      setPermModalOpen(false);
      await fetchData();
    } catch (err) {
      setPermFormError(errMsg(err, 'No se pudo guardar el permiso. Verifica los datos e inténtalo otra vez.'));
    } finally {
      setPermSubmitting(false);
    }
  };

  const handleDeletePerm = async (permission: PermissionData) => {
    const ok = await confirm({
      title: 'Eliminar permiso',
      message: `¿Eliminar el permiso «${formatPermissionName(permission.name)}»? Se quitará de todos los roles que lo tengan asignado.`,
      confirmLabel: 'Sí, eliminar',
      cancelLabel: 'Cancelar',
      variant: 'danger',
    });
    if (!ok) return;

    try {
      await roleService.deletePermission(permission.id);
      toast.success(`Se eliminó el permiso «${formatPermissionName(permission.name)}».`);
      await fetchData();
    } catch (err) {
      toast.error(errMsg(err, 'No se pudo eliminar el permiso.'));
    }
  };

  const closeDetail = useCallback(() => setDetailRole(null), []);

  return (
    <div style={{ display: 'flex', flexDirection: 'column', gap: '22px' }}>
      <PageHeader
        title="Roles y permisos"
        subtitle="Define qué puede hacer cada tipo de usuario y revisa los accesos vigentes."
        icon={<ShieldCheck size={26} />}
        accent="var(--primary)"
        breadcrumbs={[{ label: 'Administración y seguridad' }, { label: 'Roles y permisos' }]}
        actions={
          <>
            <Button variant="outline" onClick={() => void reload()} leftIcon={<RefreshCw size={16} />} isLoading={loading}>
              Actualizar
            </Button>
            {canCreate && (
              <Button onClick={openCreate} leftIcon={<Plus size={16} />}>
                Nuevo rol
              </Button>
            )}
          </>
        }
        stats={[
          { label: 'Roles', value: roles.length },
          { label: 'Permisos', value: permissions.length },
          { label: 'Módulos', value: modules.length },
          { label: 'Asignaciones', value: totalAssignments },
        ]}
      />

      <div className="roles-tabs" role="tablist" aria-label="Secciones del módulo de roles">
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'roles'}
          className={`roles-tab${activeTab === 'roles' ? ' is-active' : ''}`}
          onClick={() => setActiveTab('roles')}
        >
          <ShieldCheck size={16} aria-hidden="true" />
          Roles
          <span className="roles-tab__count">{roles.length}</span>
        </button>
        <button
          type="button"
          role="tab"
          aria-selected={activeTab === 'permisos'}
          className={`roles-tab${activeTab === 'permisos' ? ' is-active' : ''}`}
          onClick={() => setActiveTab('permisos')}
        >
          <Key size={16} aria-hidden="true" />
          Permisos
          <span className="roles-tab__count">{permissions.length}</span>
        </button>
      </div>

      {activeTab === 'roles' ? (
        <section className="roles-section" aria-label="Catálogo de roles">
          <Toolbar
            actions={
              <span className="roles-toolbar__count">
                {filteredRoles.length} de {pluralize(roles.length, 'rol', 'roles')}
              </span>
            }
          >
            <div className="search-box">
              <Search size={16} aria-hidden="true" />
              <input
                value={roleQuery}
                onChange={(event) => setRoleQuery(event.target.value)}
                placeholder="Buscar por nombre o descripción"
                aria-label="Buscar roles"
              />
              {roleQuery && (
                <button type="button" className="roles-search-clear" onClick={() => setRoleQuery('')} aria-label="Limpiar búsqueda de roles">
                  <X size={14} aria-hidden="true" />
                </button>
              )}
            </div>
            {roleQuery && (
              <Button type="button" size="sm" variant="ghost" onClick={() => setRoleQuery('')}>
                Limpiar filtros
              </Button>
            )}
          </Toolbar>

          <Card>
            <DataTable
              rows={filteredRoles}
              rowKey={(role) => role.id}
              tableClassName="data-table data-table--stack table--roles"
              sort={roleSort}
              onSortChange={setRoleSort}
              onRowClick={setDetailRole}
              activeRowKey={detailRole?.id ?? null}
              activeFilters={roleFilters}
              onClearAllFilters={() => setRoleQuery('')}
              loading={loading}
              scrollHint="Desliza para ver más columnas →"
              emptyIcon={<ShieldCheck size={24} />}
              emptyTitle={roleQuery ? 'No encontramos roles con ese término' : 'Todavía no hay roles registrados'}
              emptyDescription={
                roleQuery
                  ? `Ningún rol coincide con «${roleQuery}». Prueba con el nombre, el código o una palabra de la descripción.`
                  : 'Crea el primer rol para empezar a asignar permisos.'
              }
              emptyAction={
                roleQuery ? (
                  <Button variant="secondary" size="sm" onClick={() => setRoleQuery('')}>
                    Limpiar búsqueda
                  </Button>
                ) : canCreate ? (
                  <Button size="sm" leftIcon={<Plus size={15} />} onClick={openCreate}>
                    Crear el primer rol
                  </Button>
                ) : undefined
              }
              columns={[
                {
                  key: 'name',
                  label: 'Rol',
                  sortable: true,
                  sortBy: 'name',
                  className: 'cell-strong',
                  render: (role) => (
                    <div className="table-person">
                      <span className="table-avatar" aria-hidden="true">{roleInitials(role.name)}</span>
                      <div className="table-person__copy">
                        <span>{formatRoleName(role.name)}</span>
                      </div>
                    </div>
                  ),
                },
                {
                  key: 'description',
                  label: 'Descripción',
                  sortable: true,
                  sortBy: 'description',
                  className: 'roles-table__desc',
                  render: (role) => (
                    <span title={role.description || undefined}>{role.description || '—'}</span>
                  ),
                },
                {
                  key: 'users',
                  label: 'Usuarios',
                  sortable: true,
                  sortBy: 'users',
                  render: (role) => <Badge variant="outline" size="sm">{role.usuarios ?? 0}</Badge>,
                },
                {
                  key: 'permissions',
                  label: 'Permisos',
                  sortable: true,
                  sortBy: 'permissions',
                  render: (role) => <Badge variant="role" size="sm">{role.permissions?.length ?? 0}</Badge>,
                },
                {
                  key: 'actions',
                  label: 'Acciones',
                  align: 'center',
                  render: (role) => {
                    const protectedRole = isProtectedRole(role.name);
                    const assigned = (role.usuarios ?? 0) > 0;
                    const deleteBlocked = protectedRole || assigned;
                    return (
                      <div className="action-group">
                        <button
                          type="button"
                          className="action-btn info"
                          title="Ver detalle"
                          aria-label={`Ver detalle de ${formatRoleName(role.name)}`}
                          onClick={() => setDetailRole(role)}
                        >
                          <Eye size={15} />
                        </button>
                        {canEdit && !protectedRole && (
                          <button
                            type="button"
                            className="action-btn primary"
                            title="Editar"
                            aria-label={`Editar ${formatRoleName(role.name)}`}
                            onClick={() => openEdit(role)}
                          >
                            <Pencil size={15} />
                          </button>
                        )}
                        {canCreate && (
                          <button
                            type="button"
                            className="action-btn"
                            title="Duplicar"
                            aria-label={`Duplicar ${formatRoleName(role.name)}`}
                            onClick={() => openDuplicate(role)}
                          >
                            <Copy size={15} />
                          </button>
                        )}
                        {canDelete && (
                          <button
                            type="button"
                            className="action-btn danger"
                            title={deleteBlocked ? 'No se puede eliminar: rol base o con usuarios asignados' : 'Eliminar'}
                            aria-label={`Eliminar ${formatRoleName(role.name)}`}
                            onClick={() => handleDelete(role)}
                            disabled={deleteBlocked}
                          >
                            <Trash2 size={15} />
                          </button>
                        )}
                      </div>
                    );
                  },
                },
              ] satisfies DataTableColumn<RoleData>[]}
            />
          </Card>
        </section>
      ) : (
        <section className="roles-section" aria-label="Catálogo de permisos">
          <Card>
            <Toolbar
              actions={
                canCreate ? (
                  <Button size="sm" leftIcon={<Plus size={15} />} onClick={openCreatePerm}>
                    Nuevo permiso
                  </Button>
                ) : undefined
              }
            >
              <div className="search-box">
                <Search size={16} aria-hidden="true" />
                <input
                  value={permQuery}
                  onChange={(event) => {
                    setPermQuery(event.target.value);
                    setPage(1);
                  }}
                  placeholder="Buscar permiso, módulo o descripción"
                  aria-label="Buscar permisos"
                />
                {permQuery && (
                  <button type="button" className="roles-search-clear" onClick={() => { setPermQuery(''); setPage(1); }} aria-label="Limpiar búsqueda de permisos">
                    <X size={14} aria-hidden="true" />
                  </button>
                )}
              </div>
              <Select
                className="field-select"
                value={moduleFilter}
                onChange={(event) => {
                  setModuleFilter(event.target.value);
                  setPage(1);
                }}
                aria-label="Filtrar por módulo"
              >
                <option value="ALL">Todos los módulos ({permissions.length})</option>
                {modules.map((module) => (
                  <option key={module.module} value={module.module}>
                    {module.label} ({module.total})
                  </option>
                ))}
              </Select>
              {(permQuery || moduleFilter !== 'ALL') && (
                <Button
                  type="button"
                  variant="ghost"
                  size="sm"
                  onClick={() => {
                    setPermQuery('');
                    setModuleFilter('ALL');
                    setPage(1);
                  }}
                >
                  Limpiar filtros
                </Button>
              )}
            </Toolbar>

            <DataTable
              rows={pagePermissions}
              rowKey={(permission) => permission.id}
              tableClassName="data-table roles-permissions-table"
              sort={permSort}
              onSortChange={(nextSort: DataTableSort | null) => {
                if (nextSort) setPermSort(nextSort);
                else setPermSort({ key: 'name', direction: 'asc' });
                setPage(1);
              }}
              activeFilters={permFilters}
              onClearAllFilters={() => {
                setPermQuery('');
                setModuleFilter('ALL');
                setPage(1);
              }}
              loading={loading}
              emptyIcon={<Layers size={22} />}
              emptyTitle="Sin permisos para mostrar"
              emptyDescription={
                permQuery || moduleFilter !== 'ALL'
                  ? 'Ajusta la búsqueda o el módulo seleccionado para ver otros permisos.'
                  : 'Aún no hay permisos registrados en el sistema.'
              }
              emptyAction={
                (permQuery || moduleFilter !== 'ALL') ? (
                  <Button
                    variant="secondary"
                    size="sm"
                    onClick={() => {
                      setPermQuery('');
                      setModuleFilter('ALL');
                      setPage(1);
                    }}
                  >
                    Restablecer filtros
                  </Button>
                ) : undefined
              }
              columns={[
                {
                  key: 'name',
                  label: 'Permiso',
                  sortable: true,
                  sortBy: 'name',
                  render: (permission) => (
                    <div className="roles-permission">
                      <span className="cell-strong">{formatPermissionName(permission.name)}</span>
                    </div>
                  ),
                },
                {
                  key: 'module',
                  label: 'Módulo',
                  sortable: true,
                  sortBy: 'module',
                  render: (permission) => (
                    <Badge variant="info" size="sm">{formatModuleName(permission.module)}</Badge>
                  ),
                },
                {
                  key: 'description',
                  label: 'Descripción',
                  sortable: true,
                  sortBy: 'description',
                  render: (permission) => permission.description,
                },
                {
                  key: 'usage',
                  label: 'Roles',
                  sortable: true,
                  sortBy: 'usage',
                  render: (permission) => {
                    const usage = permissionUsage.get(permission.id) ?? 0;
                    return (
                      <span className="roles-usage" title={`${usage} roles usan este permiso`}>
                        <Users size={14} aria-hidden="true" />
                        {usage}
                      </span>
                    );
                  },
                },
                {
                  key: 'actions',
                  label: 'Acciones',
                  align: 'right',
                  render: (permission) => (
                    <div className="action-group" style={{ justifyContent: 'flex-end' }}>
                      {canEdit && (
                        <button
                          type="button"
                          className="action-btn primary"
                          title="Editar permiso"
                          aria-label={`Editar ${formatPermissionName(permission.name)}`}
                          onClick={() => openEditPerm(permission)}
                        >
                          <Pencil size={15} />
                        </button>
                      )}
                      {canDelete && (
                        <button
                          type="button"
                          className="action-btn danger"
                          title="Eliminar permiso"
                          aria-label={`Eliminar ${formatPermissionName(permission.name)}`}
                          onClick={() => handleDeletePerm(permission)}
                        >
                          <Trash2 size={15} />
                        </button>
                      )}
                    </div>
                  ),
                },
              ] satisfies DataTableColumn<PermissionData>[]}
            />

            <Pagination
              page={safePage}
              pageSize={permPageSize}
              total={filteredPermissions.length}
              onChange={setPage}
              itemLabel="permisos"
              onPageSizeChange={(nextSize) => {
                setPermPageSize(nextSize);
                setPage(1);
              }}
            />
          </Card>
        </section>
      )}

      {detailRole && (
        <RoleDetailPanel
          role={detailRole}
          canEdit={canEdit}
          onClose={closeDetail}
          onEdit={openEdit}
        />
      )}

      {roleModalOpen && (
        <Modal
          titleId="role-modal-title"
          title={editingRole ? 'Editar rol' : 'Nuevo rol'}
          subtitle={
            editingRole
              ? 'Ajusta el nombre, la descripción o los permisos de este rol.'
              : 'Crea un rol y elige los permisos que tendrá.'
          }
          icon={<ShieldCheck size={21} />}
          size="lg"
          isDirty={roleModalDirty}
          onClose={() => setRoleModalOpen(false)}
        >
          <form
            ref={roleFormRef}
            className="modal-step-form"
            onSubmit={handleSave}
          >
            {formError && (
              <div className="form-error-banner" role="alert">
                <AlertCircle size={15} />
                <span>{formError}</span>
              </div>
            )}
            <FormSummary
            icon={<ShieldCheck size={18} />}
            title={form.name.trim() ? formatRoleName(form.name) : 'Nuevo rol'}
            subtitle={form.description || 'Describe el alcance del rol'}
            meta={[`${selectedPermIds.size} de ${permissions.length} permisos seleccionados`]}
            progress={Math.round(([form.name, form.description].filter((value) => String(value ?? '').trim()).length / 2) * 100)}
            progressLabel="Nombre y descripción"
          />

          <div className="institution-stepper modal-form-stepper" aria-label="Pasos del formulario de rol">
              {ROLE_FORM_STEPS.map((step, index) => (
                <button
                  key={step.title}
                  type="button"
                  className={`institution-step${roleStep === index ? ' is-active' : ''}${index < roleStep ? ' is-complete' : ''}`}
                  aria-current={roleStep === index ? 'step' : undefined}
                  onClick={() => goRoleStep(index)}
                >
                  <span className="institution-step__number">{index + 1}</span>
                  <span className="institution-step__copy">
                    <strong>{step.title}</strong>
                    <small>{step.description}</small>
                  </span>
                </button>
              ))}
            </div>

            <div className="role-wizard-progress" aria-hidden="true">
              <span style={{ width: `${((roleStep + 1) / ROLE_FORM_STEPS.length) * 100}%` }} />
            </div>

            <div
              key={roleStep}
              ref={roleStepRef}
              className="modal-step-panel"
              tabIndex={-1}
              aria-label={`${ROLE_FORM_STEPS[roleStep].title} del formulario de rol`}
            >
              {roleStep === 0 && (
                <>
                  <h4 className="modal-step-title"><ShieldCheck size={15} /> Identidad del rol</h4>
                  <div className="modal-field-grid">
                    <FormField
                      label="Nombre del rol"
                      htmlFor="role-name"
                      icon={<ShieldCheck size={13} aria-hidden="true" />}
                      required
                      valid={form.name.trim().replace(/^ROLE_/i, '').length >= 3 && !formFieldErrors.name}
                      error={formFieldErrors.name}
                      hint="El identificador interno se genera automáticamente a partir del nombre."
                    >
                      <input
                        id="role-name"
                        className="roles-input"
                        required
                        data-autofocus
                        minLength={3}
                        maxLength={50}
                        aria-invalid={Boolean(formFieldErrors.name)}
                        value={form.name}
                        onChange={(event) => {
                          setForm((current) => ({ ...current, name: event.target.value }));
                          setFormFieldErrors((current) => {
                            if (!current.name) return current;
                            const next = { ...current };
                            delete next.name;
                            return next;
                          });
                        }}
                        placeholder="Ej. Supervisor de sede"
                      />
                    </FormField>
                    <FormField
                      label="Descripción"
                      htmlFor="role-description"
                      icon={<FileText size={13} aria-hidden="true" />}
                      required
                      valid={form.description.trim().length > 0 && !formFieldErrors.description}
                      error={formFieldErrors.description}
                      hint="Se muestra en la tarjeta del rol."
                    >
                      <input
                        id="role-description"
                        className="roles-input"
                        required
                        maxLength={255}
                        aria-invalid={Boolean(formFieldErrors.description)}
                        value={form.description}
                        onChange={(event) => {
                          setForm((current) => ({ ...current, description: event.target.value }));
                          setFormFieldErrors((current) => {
                            if (!current.description) return current;
                            const next = { ...current };
                            delete next.description;
                            return next;
                          });
                        }}
                        placeholder="Ej. Gestiona sedes y consulta reportes institucionales"
                      />
                    </FormField>
                  </div>
                  <p className="field-hint">El nombre y la descripción se usan en el catálogo de roles y en la asignación a cuentas.</p>
                </>
              )}

              {roleStep === 1 && (
                <>
                  <div className="roles-form__section">
                    <div className="roles-form__section-head">
                      <span className="field-label">
                        <ShieldCheck size={13} aria-hidden="true" /> Permisos del rol
                      </span>
                      <span className="roles-form__counter">{selectedPermIds.size} seleccionados</span>
                    </div>
                    <PermissionPicker
                      permissions={permissions}
                      selectedIds={selectedPermIds}
                      onToggle={togglePermission}
                      onToggleModule={toggleModule}
                      onSelectAll={() => setSelectedPermIds(new Set(permissions.map((permission) => permission.id)))}
                      onClear={() => setSelectedPermIds(new Set())}
                    />
                  </div>
                  <p className="field-hint">
                    Busca por nombre o descripción, o avanza módulo por módulo. Puedes continuar sin permisos
                    y asignarlos después.
                  </p>
                </>
              )}

              {roleStep === 2 && (
                <>
                  <div className="form-review" aria-label="Resumen del rol">
                    <div><span>Nombre</span><strong>{form.name.trim() ? formatRoleName(`ROLE_${form.name.trim()}`) : '-'}</strong></div>
                    <div><span>Descripción</span><strong>{form.description.trim() || '—'}</strong></div>
                    <div><span>Permisos</span><strong>{selectedPermIds.size} de {permissions.length}</strong></div>
                  </div>
                  <div className="form-review" aria-label="Permisos seleccionados por módulo">
                    {Array.from(new Set(permissions.filter((permission) => selectedPermIds.has(permission.id)).map((permission) => permission.module)))
                      .sort((a, b) => formatModuleName(a).localeCompare(formatModuleName(b), 'es'))
                      .map((module) => {
                        const selectedInModule = permissions.filter((permission) => selectedPermIds.has(permission.id) && permission.module === module);
                        return (
                          <div key={module}>
                            <span>{formatModuleName(module)}</span>
                            <strong>
                              {selectedInModule.length} {selectedInModule.length === 1 ? 'permiso' : 'permisos'}
                            </strong>
                          </div>
                        );
                      })}
                    {selectedPermIds.size === 0 && (
                      <div><span>Sin permisos</span><strong>Sin acceso adicional</strong></div>
                    )}
                  </div>
                  <p className="field-hint">
                    {editingRole
                      ? 'Revisa los cambios antes de guardar. El rol aplicará a las cuentas ya asignadas.'
                      : 'Revisa la información. Al crear el rol, podrás asignarlo a las cuentas del sistema.'}
                  </p>
                </>
              )}
            </div>

            <div className="modal-step-footer">
              <span className="modal-step-indicator">Paso {roleStep + 1} de {ROLE_FORM_STEPS.length}</span>
              <div className="modal-step-actions">
                <Button type="button" variant="secondary" onClick={() => setRoleModalOpen(false)}>Cancelar</Button>
                {roleStep > 0 && (
                  <Button type="button" variant="secondary" onClick={() => goRoleStep(roleStep - 1)}>Anterior</Button>
                )}
                {roleStep < ROLE_FORM_STEPS.length - 1 ? (
                  <Button type="button" onClick={() => goRoleStep(roleStep + 1)}>Siguiente</Button>
                ) : (
                  <Button type="submit" isLoading={submitting} leftIcon={<ShieldCheck size={16} />}>
                    {editingRole ? 'Guardar cambios' : 'Crear rol'}
                  </Button>
                )}
              </div>
            </div>
          </form>
        </Modal>
      )}

      {permModalOpen && (
        <Modal
          titleId="permission-modal-title"
          title={editingPermission ? 'Editar permiso' : 'Nuevo permiso'}
          subtitle="Los permisos se agrupan por módulo y se asignan desde el rol."
          icon={<Key size={21} color="var(--accent-cyan)" />}
          isDirty={permModalDirty}
          onClose={() => setPermModalOpen(false)}
          size="md"
        >
          <form className="roles-form" onSubmit={handleSavePerm}>
            {permFormError && (
              <div className="form-error-banner" role="alert">
                <AlertCircle size={15} />
                <span>{permFormError}</span>
              </div>
            )}

            <div className="roles-form__row">
              <FormField
                label="Módulo"
                htmlFor="permission-module"
                required
                valid={Boolean(permForm.module)}
                hint="Agrupa el permiso dentro del catálogo."
              >
                <Select
                  id="permission-module"
                  className="roles-input"
                  required
                  autoFocus
                  disabled={Boolean(editingPermission)}
                  value={permForm.module}
                  onChange={(event) => setPermForm((current) => ({ ...current, module: event.target.value }))}
                >
                  {modules.map((module) => (
                    <option key={module.module} value={module.module}>{module.label}</option>
                  ))}
                  {!modules.some((module) => module.module === permForm.module) && permForm.module && (
                    <option value={permForm.module}>{formatModuleName(permForm.module)}</option>
                  )}
                </Select>
              </FormField>
              <FormField
                label="Acción"
                htmlFor="permission-action"
                required
                valid={Boolean(permForm.action)}
                hint={`Se mostrará como «${formatPermissionName(`${permForm.module}_${permForm.action}`)}».`}
              >
                <Select
                  id="permission-action"
                  className="roles-input"
                  required
                  disabled={Boolean(editingPermission)}
                  value={permForm.action}
                  onChange={(event) => setPermForm((current) => ({ ...current, action: event.target.value }))}
                >
                  {PERMISSION_ACTIONS.map((action) => (
                    <option key={action.value} value={action.value}>{action.label}</option>
                  ))}
                  {!PERMISSION_ACTIONS.some((action) => action.value === permForm.action) && (
                    <option value={permForm.action}>{formatPermissionAction(`${permForm.module}_${permForm.action}`)}</option>
                  )}
                </Select>
              </FormField>
            </div>

            <FormField
              label="Descripción"
              htmlFor="permission-description"
              required
              valid={permForm.description.trim().length > 0}
              hint="Explica en una frase qué habilita este permiso."
            >
              <input
                id="permission-description"
                className="roles-input"
                required
                maxLength={160}
                value={permForm.description}
                onChange={(event) => setPermForm((current) => ({ ...current, description: event.target.value }))}
                placeholder="Permite registrar nuevos cursos"
              />
            </FormField>

            <footer className="roles-form__footer">
              <Button type="button" variant="secondary" onClick={() => setPermModalOpen(false)}>
                Cancelar
              </Button>
              <Button type="submit" isLoading={permSubmitting} leftIcon={<Key size={16} />}>
                {editingPermission ? 'Guardar cambios' : 'Crear permiso'}
              </Button>
            </footer>
          </form>
        </Modal>
      )}
    </div>
  );
};
