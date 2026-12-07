# Matriz de migración DORIS

## Base de datos entregada
- Integridad SQLite comprobada en el paquete de trabajo: **ok**
- Tablas detectadas: **29**
- Registros iniciales por tabla:

- `articulo`: 30
- `asiento_contable`: 3
- `asiento_detalle`: 6
- `auditoria`: 5
- `centro_costo`: 1
- `cierre_anual`: 0
- `cliente`: 1
- `configuracion_contable`: 1
- `cuenta_contable`: 67
- `denominacion`: 20
- `detalle_transferencia`: 1
- `detalles_compra`: 2
- `detalles_venta`: 0
- `facturas_compra`: 2
- `facturas_venta`: 0
- `familia`: 12
- `familia_cuenta`: 25
- `grupo`: 3
- `inventario`: 25
- `moneda`: 3
- `movimientos_inventario`: 28
- `pago_cobro`: 0
- `proveedor`: 1
- `seccion`: 3
- `sync_log`: 0
- `tasa_cambio`: 1
- `transferencia`: 1
- `usuario`: 1
- `vendedor`: 0

## Estado de esta entrega nativa

| Área | Estado en esta entrega |
|---|---|
| Aplicación Android nativa (Compose, sin WebView) | Base de proyecto creada |
| Copia inicial de SQLite original | Incluida como asset y copiada al almacenamiento privado |
| Navegación por módulos | Incluida |
| Consulta de tablas/registros | Incluida, lectura de hasta 100 filas por tabla |
| Acceso local con contraseña creada en primer inicio | Incluido |
| Alta/edición/borrado de artículos | Pendiente |
| Ventas y su lógica de stock/cobro/asiento | Pendiente |
| Compras y su lógica de stock/pago/asiento | Pendiente |
| Inventario: ajustes, transferencias y movimientos | Pendiente |
| Contabilidad: asientos, mayor, balances, cierres | Pendiente |
| Clientes, proveedores, vendedores y nomencladores CRUD | Pendiente |
| Reportes y exportaciones | Pendiente |
| Importación/exportación y sincronización manual | Pendiente |
| Licenciamiento Android | Pendiente de adaptar; no se ha omitido la validación original |
| Compilación y pruebas en dispositivo | Pendiente |

**Esta entrega NO es todavía una versión operativa completa ni una APK lista para producción.** Es una primera base nativa verificable que conserva la base SQLite y permite inspeccionar su contenido. No se deben registrar operaciones comerciales reales con esta versión.

## Reglas para completar la migración
1. Mantener nombres, claves primarias, relaciones, restricciones y reglas contables de `referencia_backend_original/models.py`.
2. Toda operación que cambie inventario debe ejecutarse en una transacción SQLite: documento, detalle, movimiento, saldo y asiento contable.
3. No borrar ni reemplazar la base existente al actualizar. Usar migraciones versionadas y copias de seguridad antes de cada migración.
4. Mantener UUID por registro para resolver sincronización entre dispositivos; definir conflictos y operaciones idempotentes antes de activar sincronización.
5. Portar permisos por rol y auditoría antes de uso multiusuario.
6. Probar escenarios de compra, venta, devolución/anulación, pago/cobro, transferencia, cierre y restauración con copias de datos.

## Rutas del backend original
El listado completo de rutas se conserva en `referencia_backend_original/routes/`.
