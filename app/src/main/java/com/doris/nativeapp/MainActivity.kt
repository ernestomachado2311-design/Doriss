package com.doris.nativeapp

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.Context
import android.util.Base64
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Module(val title: String, val subtitle: String, val tables: List<String>)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val db = LocalDb.get(this)
        setContent {
            MaterialTheme {
                DorisApp(this, db)
            }
        }
    }
}

@Composable
private fun DorisApp(context: Context, db: LocalDb) {
    val prefs = remember { context.getSharedPreferences("doris_access", Context.MODE_PRIVATE) }
    var authenticated by remember { mutableStateOf(prefs.getString("password_hash", null) == null) }
    var hasSetup by remember { mutableStateOf(prefs.getString("password_hash", null) != null) }
    var selected by remember { mutableStateOf<Module?>(null) }
    var table by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    val modules = remember {
        listOf(
            Module("Artículos", "Catálogo y precios", listOf("articulo")),
            Module("Inventario", "Existencias, movimientos y transferencias", listOf("inventario", "movimientos_inventario", "transferencia", "detalle_transferencia")),
            Module("Ventas", "Facturas y detalles de venta", listOf("facturas_venta", "detalles_venta", "pago_cobro")),
            Module("Compras", "Facturas y detalles de compra", listOf("facturas_compra", "detalles_compra")),
            Module("Clientes y proveedores", "Terceros comerciales", listOf("cliente", "proveedor", "vendedor")),
            Module("Nomencladores", "Grupos, familias, secciones y monedas", listOf("grupo", "familia", "seccion", "moneda", "denominacion", "tasa_cambio")),
            Module("Contabilidad", "Cuentas y asientos", listOf("cuenta_contable", "centro_costo", "configuracion_contable", "asiento_contable", "asiento_detalle", "cierre_anual")),
            Module("Administración", "Usuarios, auditoría y sincronización", listOf("usuario", "auditoria", "sync_log"))
        )
    }

    if (!hasSetup) {
        AccessSetup(
            onSave = { password ->
                prefs.edit().putString("password_hash", hashPassword(password)).apply()
                hasSetup = true
                authenticated = true
            }
        )
        return
    }
    if (!authenticated) {
        AccessLogin(
            onLogin = { password ->
                val saved = prefs.getString("password_hash", "") ?: ""
                if (verifyPassword(password, saved)) authenticated = true
            }
        )
        return
    }

    Scaffold(
        topBar = {
            TopAppBarCompat(
                title = if (table != null) table!!.replace('_', ' ').uppercase()
                else selected?.title ?: "DORIS",
                onBack = {
                    if (table != null) table = null else selected = null
                },
                showBack = selected != null
            )
        }
    ) { padding ->
        Column(Modifier.padding(padding).fillMaxSize().padding(16.dp)) {
            if (table != null) {
                val rows = remember(table, refresh) { db.rows(table!!) }
                Text("${db.count(table!!)} registros", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(8.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(rows) { row ->
                        ElevatedCard(Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(12.dp)) {
                                row.entries.take(6).forEach { (k, v) ->
                                    Text("$k: ${v.ifBlank { "—" }}", style = MaterialTheme.typography.bodySmall)
                                }
                            }
                        }
                    }
                }
            } else if (selected != null) {
                Text(selected!!.subtitle, style = MaterialTheme.typography.bodyMedium)
                Spacer(Modifier.height(12.dp))
                selected!!.tables.forEach { t ->
                    val exists = t in db.tables()
                    if (exists) {
                        ElevatedCard(onClick = { table = t }, modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp)) {
                            Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text(t.replace('_', ' ').replaceFirstChar { it.uppercase() }, fontWeight = FontWeight.SemiBold)
                                Text(db.count(t).toString())
                            }
                        }
                    }
                }
            } else {
                Text("Sistema de gestión local", style = MaterialTheme.typography.titleMedium)
                Text("Base de datos: SQLite en el almacenamiento privado de la aplicación.")
                Spacer(Modifier.height(12.dp))
                Text("Estado de la base: ${db.integrityCheck()}", color = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.height(12.dp))
                LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(modules) { module ->
                        ElevatedCard(onClick = { selected = module }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.padding(16.dp)) {
                                Text(module.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                Text(module.subtitle, style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                Text("Versión de migración inicial: consulta de datos importados. Las operaciones de alta, edición, venta, compra, contabilización, reportes y sincronización todavía requieren su migración funcional.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
            }
        }
    }
}

@Composable
private fun TopAppBarCompat(title: String, onBack: () -> Unit, showBack: Boolean) {
    Surface(shadowElevation = 2.dp) {
        Row(Modifier.fillMaxWidth().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            if (showBack) TextButton(onClick = onBack) { Text("← Atrás") }
            Text(title, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        }
    }
}

@Composable
private fun AccessSetup(onSave: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.Center) {
        Text("Bienvenido a DORIS", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
        Text("Crea una contraseña local para proteger los datos importados.")
        Spacer(Modifier.height(16.dp))
        OutlinedTextField(pass, { pass = it }, label = { Text("Nueva contraseña") }, singleLine = true)
        OutlinedTextField(confirm, { confirm = it }, label = { Text("Confirmar contraseña") }, singleLine = true)
        if (error.isNotBlank()) Text(error, color = MaterialTheme.colorScheme.error)
        Button(onClick = {
            if (pass.length < 10) error = "Usa al menos 10 caracteres."
            else if (pass != confirm) error = "Las contraseñas no coinciden."
            else onSave(pass)
        }, modifier = Modifier.padding(top = 12.dp)) { Text("Crear acceso") }
    }
}

@Composable
private fun AccessLogin(onLogin: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
        Text("DORIS", style = MaterialTheme.typography.headlineLarge, fontWeight = FontWeight.Bold)
        Text("Introduce tu contraseña local.")
        Spacer(Modifier.height(12.dp))
        OutlinedTextField(pass, { pass = it }, label = { Text("Contraseña") }, singleLine = true)
        Button(onClick = { onLogin(pass) }, modifier = Modifier.padding(top = 12.dp)) { Text("Entrar") }
    }
}

private fun hashPassword(password: String): String {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
    val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
    return Base64.encodeToString(salt, Base64.NO_WRAP) + ":" + Base64.encodeToString(hash, Base64.NO_WRAP)
}

private fun verifyPassword(password: String, stored: String): Boolean = try {
    val parts = stored.split(":")
    if (parts.size != 2) false else {
        val salt = Base64.decode(parts[0], Base64.NO_WRAP)
        val expected = Base64.decode(parts[1], Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
        val actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(spec).encoded
        java.security.MessageDigest.isEqual(expected, actual)
    }
} catch (_: Exception) { false }
