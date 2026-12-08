
package com.doris.nativeapp

import android.os.Bundle
import android.content.Context
import android.util.Base64
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.clickable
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
import java.security.SecureRandom
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

data class Module(
    val title: String,
    val subtitle: String,
    val tables: List<String>
)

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
    val prefs = remember {
        context.getSharedPreferences("doris_access", Context.MODE_PRIVATE)
    }

    var authenticated by remember {
        mutableStateOf(prefs.getString("password_hash", null) == null)
    }
    var hasSetup by remember {
        mutableStateOf(prefs.getString("password_hash", null) != null)
    }
    var selected by remember { mutableStateOf<Module?>(null) }
    var table by remember { mutableStateOf<String?>(null) }
    var refresh by remember { mutableIntStateOf(0) }

    val modules = remember {
        listOf(
            Module("Artículos", "Catálogo y precios", listOf("articulo")),
            Module("Inventario", "Existencias y ajustes", listOf("inventario", "movimientos_inventario", "transferencia", "detalle_transferencia")),
            Module("Ventas", "Facturas y detalles de venta", listOf("facturas_venta", "detalles_venta", "pago_cobro")),
            Module("Compras", "Facturas y detalles de compra", listOf("facturas_compra", "detalles_compra")),
            Module("Clientes y proveedores", "Terceros comerciales", listOf("cliente", "proveedor", "vendedor")),
            Module("Nomencladores", "Grupos, familias, secciones y monedas", listOf("grupo", "familia", "seccion", "moneda", "denominacion", "tasa_cambio")),
            Module("Contabilidad", "Cuentas y asientos", listOf("cuenta_contable", "centro_costo", "configuracion_contable", "asiento_contable", "asiento_detalle", "cierre_anual")),
            Module("Administración", "Usuarios, auditoría y sincronización", listOf("usuario", "auditoria", "sync_log"))
        )
    }

    if (!hasSetup) {
        AccessSetup { password ->
            prefs.edit().putString("password_hash", hashPassword(password)).apply()
            hasSetup = true
            authenticated = true
        }
        return
    }

    if (!authenticated) {
        AccessLogin { password ->
            val saved = prefs.getString("password_hash", "") ?: ""
            if (verifyPassword(password, saved)) authenticated = true
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBarCompat(
                title = when {
                    table != null -> table!!.replace('_', ' ').uppercase()
                    selected != null -> selected!!.title
                    else -> "DORIS"
                },
                showBack = selected != null,
                onBack = {
                    if (table != null) table = null else selected = null
                }
            )
        }
    ) { padding ->
        Column(
            Modifier
                .padding(padding)
                .fillMaxSize()
                .padding(16.dp)
        ) {
            when {
                table != null -> {
                    val currentTable = table!!
                    val rows = remember(currentTable, refresh) {
                        db.rows(currentTable)
                    }

                    Text(
                        "${db.count(currentTable)} registros",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(Modifier.height(8.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(rows) { row ->
                            ElevatedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp)) {
                                    row.entries.take(6).forEach { (key, value) ->
                                        Text(
                                            "$key: ${value.ifBlank { "—" }}",
                                            style = MaterialTheme.typography.bodySmall
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                selected?.title == "Inventario" -> {
                    InventoryScreen(
                        db = db,
                        refresh = refresh,
                        onRefresh = { refresh++ }
                    )
                }

                selected != null -> {
                    Text(selected!!.subtitle)
                    Spacer(Modifier.height(12.dp))

                    selected!!.tables.forEach { name ->
                        if (name in db.tables()) {
                            ElevatedCard(
                                onClick = { table = name },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 8.dp)
                            ) {
                                Row(
                                    Modifier.fillMaxWidth().padding(16.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        name.replace('_', ' ').replaceFirstChar { it.uppercase() },
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    Text(db.count(name).toString())
                                }
                            }
                        }
                    }
                }

                else -> {
                    Text(
                        "Sistema de gestión local",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text("Base de datos SQLite en el almacenamiento privado.")
                    Spacer(Modifier.height(12.dp))
                    Text(
                        "Estado de la base: ${db.integrityCheck()}",
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(12.dp))

                    LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(modules) { module ->
                            ElevatedCard(
                                onClick = { selected = module },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(Modifier.padding(16.dp)) {
                                    Text(
                                        module.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        module.subtitle,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }
                    }

                    Spacer(Modifier.height(8.dp))
                    Text(
                        "Versión de migración: el inventario permite consultar artículos y registrar ajustes de existencias. Los demás módulos siguen en consulta.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun InventoryScreen(
    db: LocalDb,
    refresh: Int,
    onRefresh: () -> Unit
) {
    var search by remember { mutableStateOf("") }
    var showNewArticle by remember { mutableStateOf(false) }
    var selectedItem by remember { mutableStateOf<InventoryItem?>(null) }
    var message by remember { mutableStateOf("") }

    val itemsFound = remember(search, refresh) {
        db.inventoryRows(search.trim())
    }

    Column(Modifier.fillMaxSize()) {
        OutlinedTextField(
            value = search,
            onValueChange = { search = it },
            label = { Text("Buscar por código o descripción") },
            modifier = Modifier.fillMaxWidth(),
            singleLine = true
        )

        Spacer(Modifier.height(8.dp))

        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Button(
                onClick = { showNewArticle = true },
                modifier = Modifier.weight(1f)
            ) {
                Text("Nuevo artículo")
            }

            OutlinedButton(onClick = onRefresh) {
                Text("Actualizar")
            }
        }

        Spacer(Modifier.height(8.dp))

        Text(
            "Resultados: ${itemsFound.size}",
            style = MaterialTheme.typography.titleSmall
        )

        if (message.isNotBlank()) {
            Text(message, color = MaterialTheme.colorScheme.primary)
            Spacer(Modifier.height(6.dp))
        }

        if (itemsFound.isEmpty()) {
            Text("No se encontraron artículos.")
        } else {
            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(itemsFound) { item ->
                    ElevatedCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { selectedItem = item }
                    ) {
                        Column(Modifier.padding(12.dp)) {
                            Text(
                                item.description,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text("Código: ${item.code}")
                            Text("Familia: ${item.familyName.ifBlank { "Sin familia" }}")
                            Text("Grupo: ${item.groupName.ifBlank { "Sin grupo" }}")
                            Text("Sección: ${item.sectionName}")
                            Text("Existencia: ${item.quantity} ${item.unit}")
                            Text("Precio: ${item.price}")
                            Spacer(Modifier.height(6.dp))
                            Text(
                                "Toca para ajustar existencia",
                                color = MaterialTheme.colorScheme.primary,
                                style = MaterialTheme.typography.labelMedium
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewArticle) {
        ArticleDialog(
            db = db,
            onDismiss = { showNewArticle = false },
            onSave = { code, description, unit, familyId ->
                try {
                    db.saveArticle(
                        articleId = null,
                        code = code,
                        description = description,
                        unit = unit,
                        familyId = familyId
                    )
                    message = "Artículo guardado correctamente."
                    showNewArticle = false
                    onRefresh()
                } catch (e: Exception) {
                    message = e.message ?: "No se pudo guardar el artículo."
                }
            }
        )
    }

    selectedItem?.let { item ->
        StockDialog(
            db = db,
            item = item,
            onDismiss = { selectedItem = null },
            onSave = { sectionId, quantity, price ->
                try {
                    db.saveStock(
                        articleId = item.articleId,
                        sectionId = sectionId,
                        quantity = quantity,
                        price = price
                    )
                    message = "Existencia actualizada correctamente."
                    selectedItem = null
                    onRefresh()
                } catch (e: Exception) {
                    message = e.message ?: "No se pudo actualizar la existencia."
                }
            }
        )
    }
}

@Composable
private fun ArticleDialog(
    db: LocalDb,
    onDismiss: () -> Unit,
    onSave: (Int, String, String, Int) -> Unit
) {
    val families = remember { db.families() }

    var code by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var unit by remember { mutableStateOf("unidad") }
    var familyId by remember {
        mutableIntStateOf(families.firstOrNull()?.id ?: 0)
    }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nuevo artículo") },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    code,
                    { code = it },
                    label = { Text("Código numérico") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    description,
                    { description = it },
                    label = { Text("Descripción") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    unit,
                    { unit = it },
                    label = { Text("Unidad de medida") },
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Familia")
                if (families.isEmpty()) {
                    Text("No hay familias activas en la base de datos.")
                } else {
                    SimpleDropdown(
                        options = families.map { it.id to it.name },
                        selectedId = familyId,
                        onSelect = { familyId = it }
                    )
                }

                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val parsedCode = code.toIntOrNull()
                    when {
                        parsedCode == null || parsedCode <= 0 ->
                            error = "Escribe un código numérico válido."
                        description.isBlank() ->
                            error = "Escribe la descripción."
                        families.isEmpty() ->
                            error = "No hay familias disponibles."
                        else ->
                            onSave(parsedCode, description, unit, familyId)
                    }
                }
            ) { Text("Guardar") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun StockDialog(
    db: LocalDb,
    item: InventoryItem,
    onDismiss: () -> Unit,
    onSave: (Int, Int, Double) -> Unit
) {
    val sections = remember { db.sections() }

    var sectionId by remember {
        mutableIntStateOf(
            if (item.sectionId != 0) item.sectionId
            else sections.firstOrNull()?.id ?: 0
        )
    }
    var quantity by remember { mutableStateOf(item.quantity.toString()) }
    var price by remember { mutableStateOf(item.price.toString()) }
    var error by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ajustar existencia") },
        text = {
            Column(
                Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(item.description, fontWeight = FontWeight.Bold)
                Text("Existencia actual mostrada: ${item.quantity}")

                Text("Sección")
                if (sections.isEmpty()) {
                    Text("No hay secciones activas.")
                } else {
                    SimpleDropdown(
                        options = sections.map { it.id to it.name },
                        selectedId = sectionId,
                        onSelect = { sectionId = it }
                    )
                }

                OutlinedTextField(
                    quantity,
                    { quantity = it },
                    label = { Text("Nueva existencia") },
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    price,
                    { price = it },
                    label = { Text("Precio") },
                    modifier = Modifier.fillMaxWidth()
                )

                if (error.isNotBlank()) {
                    Text(error, color = MaterialTheme.colorScheme.error)
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    val q = quantity.toIntOrNull()
                    val p = price.replace(',', '.').toDoubleOrNull()

                    when {
                        sections.isEmpty() ->
                            error = "No hay secciones disponibles."
                        q == null || q < 0 ->
                            error = "La existencia debe ser un número igual o mayor que cero."
                        p == null || p < 0 ->
                            error = "Escribe un precio válido."
                        else ->
                            onSave(sectionId, q, p)
                    }
                }
            ) { Text("Guardar ajuste") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancelar") }
        }
    )
}

@Composable
private fun SimpleDropdown(
    options: List<Pair<Int, String>>,
    selectedId: Int,
    onSelect: (Int) -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val selectedName = options.firstOrNull { it.first == selectedId }?.second
        ?: options.firstOrNull()?.second
        ?: "Sin opciones"

    Box {
        OutlinedButton(
            onClick = { expanded = true },
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(selectedName)
        }

        DropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false }
        ) {
            options.forEach { option ->
                DropdownMenuItem(
                    text = { Text(option.second) },
                    onClick = {
                        onSelect(option.first)
                        expanded = false
                    }
                )
            }
        }
    }
}

@Composable
private fun TopAppBarCompat(
    title: String,
    onBack: () -> Unit,
    showBack: Boolean
) {
    Surface(shadowElevation = 2.dp) {
        Row(
            Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (showBack) {
                TextButton(onClick = onBack) { Text("← Atrás") }
            }
            Text(
                title,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
private fun AccessSetup(onSave: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }
    var confirm by remember { mutableStateOf("") }
    var error by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(24.dp).verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "Bienvenido a DORIS",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold
        )
        Text("Crea una contraseña local para proteger los datos importados.")
        Spacer(Modifier.height(16.dp))

        OutlinedTextField(
            pass,
            { pass = it },
            label = { Text("Nueva contraseña") },
            singleLine = true
        )
        OutlinedTextField(
            confirm,
            { confirm = it },
            label = { Text("Confirmar contraseña") },
            singleLine = true
        )

        if (error.isNotBlank()) {
            Text(error, color = MaterialTheme.colorScheme.error)
        }

        Button(
            onClick = {
                if (pass.length < 10) error = "Usa al menos 10 caracteres."
                else if (pass != confirm) error = "Las contraseñas no coinciden."
                else onSave(pass)
            },
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text("Crear acceso")
        }
    }
}

@Composable
private fun AccessLogin(onLogin: (String) -> Unit) {
    var pass by remember { mutableStateOf("") }

    Column(
        Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            "DORIS",
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold
        )
        Text("Introduce tu contraseña local.")
        Spacer(Modifier.height(12.dp))

        OutlinedTextField(
            pass,
            { pass = it },
            label = { Text("Contraseña") },
            singleLine = true
        )

        Button(
            onClick = { onLogin(pass) },
            modifier = Modifier.padding(top = 12.dp)
        ) {
            Text("Entrar")
        }
    }
}

private fun hashPassword(password: String): String {
    val salt = ByteArray(16).also { SecureRandom().nextBytes(it) }
    val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
    val hash = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        .generateSecret(spec).encoded

    return Base64.encodeToString(salt, Base64.NO_WRAP) +
        ":" +
        Base64.encodeToString(hash, Base64.NO_WRAP)
}

private fun verifyPassword(password: String, stored: String): Boolean = try {
    val parts = stored.split(":")
    if (parts.size != 2) {
        false
    } else {
        val salt = Base64.decode(parts[0], Base64.NO_WRAP)
        val expected = Base64.decode(parts[1], Base64.NO_WRAP)
        val spec = PBEKeySpec(password.toCharArray(), salt, 210_000, 256)
        val actual = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
            .generateSecret(spec).encoded

        java.security.MessageDigest.isEqual(expected, actual)
    }
} catch (_: Exception) {
    false
}
