package com.buzdar.nexora.admin

import android.os.Bundle
import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.background
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import android.net.Uri
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.Image
import androidx.compose.ui.graphics.asImageBitmap
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.UUID
import org.json.JSONObject
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val ADMIN_UID = "xo2uu4HMFWSIeetnON02Pb2aopY2"
private fun newProductCode(): String = "BNX-" + UUID.randomUUID().toString().replace("-", "").take(10).uppercase()
private fun initFirebase(activity: ComponentActivity) {
    if (FirebaseApp.getApps(activity).isEmpty()) {
        val options = FirebaseOptions.Builder()
            .setApiKey(("AIzaSyDq_YkWpKOtqiazUSqd" + "OXVSgKXLiCszacA"))
            .setApplicationId("1:395641776954:web:50872160939e777fcb7e03")
            .setProjectId("buzdar-customer-service")
            .setGcmSenderId("395641776954")
            .setStorageBucket("buzdar-customer-service.firebasestorage.app")
            .build()
        FirebaseApp.initializeApp(activity, options)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initFirebase(this)
        if (FirebaseAuth.getInstance().currentUser?.uid == ADMIN_UID) FirebaseMessaging.getInstance().subscribeToTopic("admin_orders")
        setContent { NexoraAdminApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexoraAdminApp() {
    val context = LocalContext.current
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(auth.currentUser) }
    var allowed by remember { mutableStateOf(user?.uid == ADMIN_UID) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Dashboard") }
    var message by remember { mutableStateOf("") }
    var dashboardSummary by remember { mutableStateOf("Loading dashboard totals…") }
    var orderCount by remember { mutableIntStateOf(0) }
    var repairCount by remember { mutableIntStateOf(0) }
    var productCount by remember { mutableIntStateOf(0) }
    var customerCount by remember { mutableIntStateOf(0) }
    var newOrderCount by remember { mutableIntStateOf(0) }
    var pendingOrderCount by remember { mutableIntStateOf(0) }
    var orderNewCount by remember { mutableIntStateOf(0) }
    var repairNewCount by remember { mutableIntStateOf(0) }
    var pubgNewCount by remember { mutableIntStateOf(0) }
    var orderPendingCount by remember { mutableIntStateOf(0) }
    var repairPendingCount by remember { mutableIntStateOf(0) }
    var pubgPendingCount by remember { mutableIntStateOf(0) }
    var totalRevenue by remember { mutableStateOf(0.0) }
    var recentOrders by remember { mutableStateOf(listOf<Pair<String,Map<String,Any>>>()) }
    var rows by remember { mutableStateOf(listOf<Pair<String,Map<String,Any>>>()) }
    var flashProductId by remember { mutableStateOf("") }
    var flashDiscount by remember { mutableStateOf("10") }
    var flashDays by remember { mutableStateOf("1") }
    var flashProductMenu by remember { mutableStateOf(false) }
    var productName by remember { mutableStateOf("") }
    var searchProducts by remember { mutableStateOf("") }
    var editingId by remember { mutableStateOf<String?>(null) }
    var editName by remember { mutableStateOf("") }
    var editCategory by remember { mutableStateOf("") }
    var editDescription by remember { mutableStateOf("") }
    var editPrice by remember { mutableStateOf("") }
    var editQuantity by remember { mutableStateOf("") }
    var editPhoto by remember { mutableStateOf<Uri?>(null) }
    val editPhotoPicker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { editPhoto = it }
    val notificationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val predefinedCategories = listOf(
        "Mobile Accessories", "Computer Accessories", "Electronic Accessories",
        "Software & Digital Services", "Keyboards & Mouse", "Networking Products",
        "Headphones & Earbuds", "Headphones & Handsfree", "Chargers & Cables",
        "Batteries", "TV Remotes", "MP3 Players & Speakers",
        "Electrical Accessories", "Repairing Parts", "Other Items"
    )
    var categoryOptions by remember { mutableStateOf(predefinedCategories) }
    var categoryExpanded by remember { mutableStateOf(false) }
    var category by remember { mutableStateOf("Computer Accessories") }
    var salePrice by remember { mutableStateOf("") }
    var purchasePrice by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("0") }
    var description by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { photo = it }

    fun isHistoryStatus(value: Any?): Boolean = value?.toString()?.trim()?.lowercase() in setOf("completed","done","cancelled","canceled","refunded","payment rejected")
    fun load(collection: String) {
        if(collection=="Pending Orders") {
            scope.launch {
                try {
                    val names=listOf("orders","repairRequests","pubgRequests")
                    val all=names.flatMap { name -> db.collection(name).get().await().documents.filter { it.getBoolean("adminStatusUpdated")==true && !isHistoryStatus(it.get("status")) }.map { it.id to (it.data.orEmpty()+("_recordType" to when(name){"orders"->"Order";"repairRequests"->"Repair";else->"PUBG UC"})) } }
                    rows=all
                    message=if(rows.isEmpty()) "No pending orders, repairs or UC requests." else ""
                } catch(e:Exception) { message="PENDING LOAD FAILED: "+e.localizedMessage }
            }
            return
        }
        if(collection=="History") {
            scope.launch {
                try {
                    val names=listOf("orders","repairRequests","pubgRequests")
                    val all=names.flatMap { name ->
                        db.collection(name).get().await().documents
                            .filter { isHistoryStatus(it.get("status")) }
                            .map { it.id to (it.data.orEmpty()+("_recordType" to when(name){"orders"->"Order";"repairRequests"->"Repair";else->"PUBG UC"})) }
                    }
                    rows=all.sortedByDescending { (_,data) -> data["updatedAt"]?.toString() ?: data["createdAt"]?.toString().orEmpty() }
                    message=if(rows.isEmpty()) "No completed or cancelled records in history." else ""
                } catch(e:Exception) { message="HISTORY LOAD FAILED: ${e.localizedMessage}" }
            }
            return
        }
        db.collection(collection).get().addOnSuccessListener { snap ->
            val loadedRows = snap.documents.map { doc ->
                val data = doc.data.orEmpty()
                if (collection == "inventory" && data["productCode"]?.toString().isNullOrBlank()) {
                    val generatedCode = newProductCode()
                    doc.reference.update("productCode", generatedCode)
                    doc.id to (data + ("productCode" to generatedCode))
                } else doc.id to data
            }
            rows = loadedRows.filter { !isHistoryStatus(it.second["status"]) && it.second["adminStatusUpdated"] != true }
            if (collection == "inventory") {
                val savedCategories = snap.documents.mapNotNull { it.getString("category") }
                    .map { it.trim() }.filter { it.isNotBlank() }
                categoryOptions = (predefinedCategories + savedCategories).distinct().sorted()
                if (category !in categoryOptions) category = categoryOptions.firstOrNull() ?: "Computer Accessories"
            }
            message = if(rows.isEmpty()) "No active records found." else ""
        }.addOnFailureListener { message = "FIRESTORE ERROR: ${it.localizedMessage}" }
    }
    LaunchedEffect(allowed, tab) {
        if (allowed && tab == "Dashboard") {
            dashboardSummary = "Loading dashboard totals…"
            try {
                val repairs = db.collection("repairRequests").get().await()
                val products = db.collection("inventory").get().await()
                val pubg = db.collection("pubgRequests").get().await()
                repairCount = repairs.documents.count { !isHistoryStatus(it.get("status")) }
                productCount = products.size()
                dashboardSummary = "Dashboard totals are live."
            } catch (e: Exception) { dashboardSummary = "Dashboard totals unavailable: ${e.localizedMessage}" }
        }
    }
    DisposableEffect(allowed) {
        if (allowed) {
            val registrations = listOf("orders", "repairRequests", "pubgRequests").map { collection ->
                var initialSnapshot = true
                db.collection(collection).addSnapshotListener { snapshot, error ->
                    if (error != null) {
                        dashboardSummary = "Live request updates unavailable: " + error.localizedMessage
                    } else if (snapshot != null) {
                        val docs = snapshot.documents
                        if (!initialSnapshot) {
                            snapshot.documentChanges.filter { it.type == com.google.firebase.firestore.DocumentChange.Type.ADDED }.forEach { change ->
                                if (Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED) {
                                    val customer = change.document.getString("customerName") ?: change.document.getString("name") ?: "Customer"
                                    val kind = when(collection) { "repairRequests" -> "Repair Request"; "pubgRequests" -> "PUBG UC Order"; else -> "Product Order" }
                                    showAdminOrderNotification(context, change.document.id, customer, kind)
                                }
                            }
                        }
                        initialSnapshot = false
                        val active = docs.filter { !isHistoryStatus(it.get("status")) }
                        val newCount = active.count { document ->
                            val status = document.get("status")?.toString()?.trim()?.lowercase()?.replace(Regex("[_-]+"), " ")?.replace(Regex("\\s+"), " ").orEmpty()
                            document.getBoolean("adminStatusUpdated") != true && status in setOf("new", "order placed", "order received", "pending", "pending admin approval")
                        }
                        val pendingCount = active.count { it.getBoolean("adminStatusUpdated") == true }
                        if (collection == "orders") {
                            orderCount = active.size
                            customerCount = docs.mapNotNull { it.getString("customerUid") }.distinct().size
                            totalRevenue = docs.filter {
                                it.getString("paymentStatus")?.equals("Verified", true) == true ||
                                it.getString("paymentMethod")?.equals("cod", true) == true ||
                                it.getString("paymentStatus")?.equals("Cash on Delivery", true) == true
                            }.sumOf { (it.get("total") as? Number)?.toDouble() ?: (it.get("totalAmount") as? Number)?.toDouble() ?: 0.0 }
                            recentOrders = active.sortedByDescending { it.getTimestamp("createdAt")?.seconds ?: 0L }.take(3).map { it.id to it.data.orEmpty() }
                        }
                        when(collection) {
                            "orders" -> { orderNewCount = newCount; orderPendingCount = pendingCount }
                            "repairRequests" -> { repairNewCount = newCount; repairPendingCount = pendingCount }
                            "pubgRequests" -> { pubgNewCount = newCount; pubgPendingCount = pendingCount }
                        }
                        newOrderCount = orderNewCount + repairNewCount + pubgNewCount
                        pendingOrderCount = orderPendingCount + repairPendingCount + pubgPendingCount
                        dashboardSummary = "Live order, repair and PUBG UC alerts connected."
                    }
                }
            }
            onDispose { registrations.forEach { it.remove() } }
        } else onDispose { }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF22D3EE), secondary = androidx.compose.ui.graphics.Color(0xFF06B6D4), tertiary = androidx.compose.ui.graphics.Color(0xFF67E8F9), background = androidx.compose.ui.graphics.Color(0xFF071722), surface = androidx.compose.ui.graphics.Color(0xFF102A38))) {
        Scaffold(topBar = { TopAppBar(title={Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){Box(Modifier.size(40.dp).background(Brush.linearGradient(listOf(Color(0xFF00D9F5),Color(0xFF0879C9))),RoundedCornerShape(12.dp)),contentAlignment=androidx.compose.ui.Alignment.Center){Text("N",color=Color(0xFF041B32),fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineMedium)};Column(verticalArrangement=Arrangement.spacedBy(0.dp)){Text("BUZDAR NEXORA",fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.titleMedium);Text("ADMIN CONTROL CENTER",style=MaterialTheme.typography.labelSmall,color=Color(0xFF22D3EE))}}},actions={ if(allowed) IconButton(onClick={auth.signOut();user=null;allowed=false}){Icon(Icons.Default.Logout,"Sign out",tint=Color(0xFF8BEFFF))} },colors=TopAppBarDefaults.topAppBarColors(containerColor=Color(0xFF092330),titleContentColor=Color.White) ) }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if (!allowed) {
                    item { Text("Admin Secure Login",style=MaterialTheme.typography.headlineSmall) }
                    item { OutlinedTextField(email,{email=it},label={Text("Admin email")},modifier=Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(password,{password=it},label={Text("Password")},modifier=Modifier.fillMaxWidth()) }
                    item { Button(onClick={scope.launch { try { val result=auth.signInWithEmailAndPassword(email.trim(),password).await();user=result.user;allowed=result.user?.uid==ADMIN_UID;if(!allowed){auth.signOut();message="Access denied: this account is not the authorized admin."}else {message="Admin access granted.";FirebaseMessaging.getInstance().subscribeToTopic("admin_orders").addOnFailureListener { error -> message="PUSH SETUP FAILED: "+error.localizedMessage }} ;if(Build.VERSION.SDK_INT>=33 && ContextCompat.checkSelfPermission(context,Manifest.permission.POST_NOTIFICATIONS)!=PackageManager.PERMISSION_GRANTED) notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }catch(e:Exception){message="LOGIN FAILED: ${e.localizedMessage}"} }},modifier=Modifier.fillMaxWidth()){Text("Sign In")} }
                    item { Text("Only the authorized Buzdar Admin account can access this app.") }
                } else {
                    item {
                        Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(24.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF062B49))) {
                            Row(Modifier.fillMaxWidth().background(Brush.horizontalGradient(listOf(Color(0xFF041B36),Color(0xFF075A83),Color(0xFF00AFC6)))).padding(horizontal=18.dp,vertical=17.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                                Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                    Text("BUZDAR ADMIN",color=Color(0xFF48E9FF),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.headlineSmall)
                                    Text("Business Control Panel",color=Color.White,fontWeight=FontWeight.SemiBold,style=MaterialTheme.typography.titleMedium)
                                    Text("Smart operations. Trusted service.",color=Color(0xFFB8F5FF),style=MaterialTheme.typography.bodyMedium)
                                }
                                Box(Modifier.size(62.dp).background(Color(0x2222D3EE),RoundedCornerShape(18.dp)),contentAlignment=androidx.compose.ui.Alignment.Center) { Icon(Icons.Default.AdminPanelSettings,null,tint=Color(0xFF4CEBFF),modifier=Modifier.size(42.dp)) }
                            }
                        }
                    }
                    item {
                        Column(verticalArrangement=Arrangement.spacedBy(3.dp)) {
                            Text("Dashboard Overview",style=MaterialTheme.typography.headlineSmall,fontWeight=FontWeight.ExtraBold,color=Color(0xFFF2FAFF))
                            Text("Manage your business efficiently",color=Color(0xFFB3C8D5),style=MaterialTheme.typography.bodyMedium)
                        }
                    }
                    item {
                        Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(14.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF102E42))) {
                            Row(Modifier.padding(horizontal=12.dp,vertical=10.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Icon(Icons.Default.AccountCircle,null,tint=Color(0xFF35DDF5),modifier=Modifier.size(22.dp))
                                Text("  Signed in: ${user?.email ?: "Admin"}",color=Color(0xFFD7EAF3),style=MaterialTheme.typography.bodySmall,maxLines=1)
                            }
                        }
                    }
                    item {
                        Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                            listOf("Dashboard","Products","All Products","Orders","Pending Orders","Repair & Services","PUBG UC","Flash Deals","UC Rates","History").forEach { t ->
                                val icon=when(t){"Dashboard"->Icons.Default.Dashboard;"Products","All Products"->Icons.Default.Inventory2;"Orders","Pending Orders"->Icons.Default.ShoppingCart;"Repair & Services"->Icons.Default.Build;"PUBG UC"->Icons.Default.SportsEsports;"Flash Deals"->Icons.Default.LocalOffer;"UC Rates"->Icons.Default.Payments;else->Icons.Default.History}
                                FilterChip(selected=tab==t,onClick={tab=t;when(t){"Products","All Products","Flash Deals"->load("inventory");"Orders"->load("orders");"Pending Orders"->load("Pending Orders");"Repair & Services"->load("repairRequests");"PUBG UC"->load("pubgRequests");"UC Rates"->load("pubgPackages");"History"->{load("History")};else->message=""}},label={Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(5.dp)){Text(t,maxLines=1);if(t=="Orders" && newOrderCount>0) Surface(shape=RoundedCornerShape(20.dp),color=Color(0xFFE53945)){Text(newOrderCount.toString(),Modifier.padding(horizontal=6.dp,vertical=2.dp),color=Color.White,style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)}}},leadingIcon={Icon(icon,null,modifier=Modifier.size(17.dp))},modifier=Modifier.height(42.dp),colors=FilterChipDefaults.filterChipColors(selectedContainerColor=Color(0xFF087EB4),selectedLabelColor=Color.White,selectedLeadingIconColor=Color.White))
                            }
                        }
                    }
                    if(tab=="Dashboard") {
                        item {
                            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(26.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF071D36))) {
                                Box(Modifier.fillMaxWidth().background(Brush.linearGradient(listOf(Color(0xFF073B70),Color(0xFF075B91),Color(0xFF06172D)))).padding(20.dp)) {
                                    Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                                        Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                            Text("TECH PRO BLUE",color=Color(0xFF55DFFF),fontWeight=FontWeight.Black,style=MaterialTheme.typography.labelLarge)
                                            Text("Admin Dashboard",color=Color.White,fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.headlineMedium)
                                            Text("Your business at a glance",color=Color(0xFFB9DDF5),style=MaterialTheme.typography.bodyMedium)
                                            Surface(shape=RoundedCornerShape(30.dp),color=Color(0xFF0B6C83)) { Text("●  LIVE CONTROL CENTER",Modifier.padding(horizontal=11.dp,vertical=6.dp),color=Color(0xFF9DF4FF),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold) }
                                        }
                                        Box(Modifier.size(76.dp).background(Brush.linearGradient(listOf(Color(0xFF16C8F5),Color(0xFF1763C5))),RoundedCornerShape(24.dp)),contentAlignment=androidx.compose.ui.Alignment.Center) {
                                            Icon(Icons.Default.SpaceDashboard,null,tint=Color.White,modifier=Modifier.size(46.dp))
                                        }
                                    }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Text("BUSINESS OVERVIEW",color=Color(0xFF7DDFFF),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelLarge)
                                Text("REAL-TIME DATA",color=Color(0xFF80AFCB),style=MaterialTheme.typography.labelSmall)
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                Card(onClick={tab="Orders";load("orders")},modifier=Modifier.weight(1f).height(132.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF0B3155))) {
                                    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.SpaceBetween) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Icon(Icons.Default.ShoppingBag,null,tint=Color(0xFF54DFFF),modifier=Modifier.size(25.dp));Icon(Icons.Default.ArrowOutward,null,tint=Color(0xFF77BDE5),modifier=Modifier.size(17.dp)) }
                                        Text("TOTAL ORDERS",color=Color(0xFFA9CBE2),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                                        Text(orderCount.toString(),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineLarge)
                                    }
                                }
                                Card(onClick={tab="Repair & Services";load("repairRequests")},modifier=Modifier.weight(1f).height(132.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF103D50))) {
                                    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.SpaceBetween) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Icon(Icons.Default.Handyman,null,tint=Color(0xFF4FE6D0),modifier=Modifier.size(25.dp));Icon(Icons.Default.ArrowOutward,null,tint=Color(0xFF77CDBF),modifier=Modifier.size(17.dp)) }
                                        Text("REPAIR REQUESTS",color=Color(0xFFA9DCD5),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                                        Text(repairCount.toString(),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineLarge)
                                    }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                Card(onClick={tab="All Products";load("inventory")},modifier=Modifier.weight(1f).height(132.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF173B68))) {
                                    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.SpaceBetween) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Icon(Icons.Default.Inventory2,null,tint=Color(0xFF8AB8FF),modifier=Modifier.size(25.dp));Icon(Icons.Default.ArrowOutward,null,tint=Color(0xFF9ABCF0),modifier=Modifier.size(17.dp)) }
                                        Text("ALL PRODUCTS",color=Color(0xFFB8D0F3),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                                        Text(productCount.toString(),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineLarge)
                                    }
                                }
                                Card(onClick={tab="Customers";load("orders")},modifier=Modifier.weight(1f).height(132.dp),shape=RoundedCornerShape(20.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF26345F))) {
                                    Column(Modifier.fillMaxSize().padding(14.dp),verticalArrangement=Arrangement.SpaceBetween) {
                                        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) { Icon(Icons.Default.Groups,null,tint=Color(0xFFC2A8FF),modifier=Modifier.size(25.dp));Icon(Icons.Default.ArrowOutward,null,tint=Color(0xFFC2A8FF),modifier=Modifier.size(17.dp)) }
                                        Text("CUSTOMERS",color=Color(0xFFD1C5F2),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold)
                                        Text(customerCount.toString(),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineLarge)
                                    }
                                }
                            }
                        }
                        item {
                            Card(onClick={tab="Orders";load("orders")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF3B172B))) {
                                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                                    Column(verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                        Text("NEW ORDERS",color=Color(0xFFFFA9B7),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelLarge)
                                        Text("Orders waiting for your review",color=Color(0xFFFFDCE2),style=MaterialTheme.typography.bodySmall)
                                    }
                                    Box(Modifier.size(52.dp).background(Color(0xFFD52F59),RoundedCornerShape(18.dp)),contentAlignment=androidx.compose.ui.Alignment.Center) { Text(newOrderCount.toString(),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineSmall) }
                                }
                            }
                        }
                        item {
                            Card(onClick={tab="Pending Orders";load("Pending Orders")},modifier=Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF123A43))) {
                                Row(Modifier.fillMaxWidth().padding(16.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.SpaceBetween) {
                                    Column { Text("PENDING ORDERS",color=Color(0xFF8AF4E5),fontWeight=FontWeight.ExtraBold);Text("Orders, repairs and UC in progress",color=Color(0xFFCBF7F1),style=MaterialTheme.typography.bodySmall) }
                                    Box(Modifier.size(52.dp).background(Color(0xFF087F83),RoundedCornerShape(18.dp)),contentAlignment=androidx.compose.ui.Alignment.Center) { Text(pendingOrderCount.toString(),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineSmall) }
                                }
                            }
                        }
                        item {
                            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(22.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF092D48))) {
                                Column(Modifier.padding(17.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                        Column(verticalArrangement=Arrangement.spacedBy(3.dp)) { Text("REVENUE SUMMARY",color=Color(0xFF83DFFF),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelLarge);Text("Verified payments & COD",color=Color(0xFF9CBED2),style=MaterialTheme.typography.bodySmall) }
                                        Icon(Icons.Default.TrendingUp,null,tint=Color(0xFF4DE2C1),modifier=Modifier.size(28.dp))
                                    }
                                    Text("PKR "+String.format(java.util.Locale.US,"%,.0f",totalRevenue),color=Color.White,fontWeight=FontWeight.Black,style=MaterialTheme.typography.headlineLarge)
                                    Box(Modifier.fillMaxWidth().height(7.dp).background(Color(0xFF174B69),RoundedCornerShape(20.dp))) {
                                        Box(Modifier.fillMaxWidth(0.72f).fillMaxHeight().background(Brush.horizontalGradient(listOf(Color(0xFF12B8E8),Color(0xFF39E0C2))),RoundedCornerShape(20.dp)))
                                    }
                                }
                            }
                        }
                        item {
                            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                Column(verticalArrangement=Arrangement.spacedBy(2.dp)) { Text("RECENT ORDERS",color=Color(0xFF7DDFFF),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelLarge);Text("Latest customer activity",color=Color(0xFF9CBED2),style=MaterialTheme.typography.bodySmall) }
                                TextButton(onClick={tab="Orders";load("orders")}) { Text("VIEW ALL",color=Color(0xFF50DDF5),fontWeight=FontWeight.Bold) }
                            }
                        }
                        items(recentOrders) { (id,data) ->
                            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(17.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF102C45))) {
                                Row(Modifier.fillMaxWidth().padding(14.dp),horizontalArrangement=Arrangement.SpaceBetween,verticalAlignment=androidx.compose.ui.Alignment.CenterVertically) {
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(4.dp)) {
                                        Text("#${id.take(8).uppercase()}",color=Color(0xFF83E8FF),fontWeight=FontWeight.ExtraBold)
                                        Text(data["customerName"]?.toString() ?: data["name"]?.toString() ?: "Customer",color=Color.White,fontWeight=FontWeight.SemiBold)
                                        Text("PKR ${data["total"] ?: "—"}",color=Color(0xFFA9C6D9),style=MaterialTheme.typography.bodySmall)
                                    }
                                    Surface(shape=RoundedCornerShape(20.dp),color=Color(0xFF164A51)) { Text(data["status"]?.toString() ?: "New",Modifier.padding(horizontal=10.dp,vertical=6.dp),color=Color(0xFF82F4D4),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall) }
                                }
                            }
                        }
                        item {
                            Card(Modifier.fillMaxWidth(),shape=RoundedCornerShape(18.dp),colors=CardDefaults.cardColors(containerColor=Color(0xFF0C3045))) {
                                Row(Modifier.fillMaxWidth().padding(15.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    Icon(Icons.Default.VerifiedUser,null,tint=Color(0xFF43E69A),modifier=Modifier.size(30.dp))
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) { Text("SYSTEM STATUS",color=Color.White,fontWeight=FontWeight.ExtraBold);Text("Connected to BUZDAR NEXORA Firebase",color=Color(0xFF9CEBDB),style=MaterialTheme.typography.bodySmall) }
                                    Surface(shape=RoundedCornerShape(30.dp),color=Color(0xFF164A51)) { Text("ONLINE",Modifier.padding(horizontal=9.dp,vertical=5.dp),color=Color(0xFF6FFFD2),style=MaterialTheme.typography.labelSmall,fontWeight=FontWeight.Bold) }
                                }
                            }
                        }
                    }
                    if(tab=="All Products") {
                        item { Text("All Added Products",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.Bold) }
                        item { OutlinedTextField(searchProducts,{searchProducts=it},label={Text("Search all products")},modifier=Modifier.fillMaxWidth()) }
                        items(rows.filter { (_,d) -> searchProducts.isBlank() || d["name"]?.toString()?.contains(searchProducts,true)==true || d["category"]?.toString()?.contains(searchProducts,true)==true }) { (id,d) ->
                            Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF102E42))) {
                                Row(Modifier.fillMaxWidth().padding(10.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                    AdminProductImage(d["imageUrl"]?.toString().orEmpty(),Modifier.size(92.dp))
                                    Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                        Text(d["name"]?.toString() ?: "Product",color=Color.White,fontWeight=FontWeight.Bold)
                                        Text("Code: ${d["productCode"] ?: "Assigning…"}",color=Color(0xFF55DFF4),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelMedium)
                                        Text("PKR ${d["salePrice"] ?: "—"} • Stock ${d["quantity"] ?: "—"}",color=Color(0xFFB9D7E4),style=MaterialTheme.typography.bodySmall)
                                        Text(d["category"]?.toString() ?: "Uncategorised",color=Color(0xFF9CBED2),style=MaterialTheme.typography.bodySmall)
                                        OutlinedButton(onClick={editingId=id;editName=d["name"]?.toString().orEmpty();editCategory=d["category"]?.toString().orEmpty();editDescription=d["description"]?.toString().orEmpty();editPrice=d["salePrice"]?.toString().orEmpty();editQuantity=d["quantity"]?.toString().orEmpty();editPhoto=null}) { Text("Edit Product") }
                                    }
                                }
                            }
                        }
                        if(editingId!=null) {
                            item { Text("Edit Product Details",style=MaterialTheme.typography.titleMedium,fontWeight=FontWeight.Bold) }
                            item { OutlinedTextField(editName,{editName=it},label={Text("Product name")},modifier=Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(editCategory,{editCategory=it},label={Text("Category")},modifier=Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(editPrice,{editPrice=it},label={Text("Sale price PKR")},modifier=Modifier.fillMaxWidth()) }
                            item { OutlinedTextField(editDescription,{editDescription=it},label={Text("Description")},modifier=Modifier.fillMaxWidth(),minLines=2) }
                            item { OutlinedTextField(editQuantity,{editQuantity=it},label={Text("Stock quantity")},modifier=Modifier.fillMaxWidth()) }
                            item { OutlinedButton(onClick={editPhotoPicker.launch("image/*")},modifier=Modifier.fillMaxWidth()) { Text(if(editPhoto==null) "Replace product picture (optional)" else "New picture selected") } }
                            item { Button(onClick={scope.launch { try {
                                if(user?.uid!=ADMIN_UID) throw Exception("Admin authorization required.")
                                val id=editingId ?: throw Exception("Select a product.")
                                val price=editPrice.toDoubleOrNull() ?: throw Exception("Enter a valid sale price.")
                                val stock=editQuantity.toIntOrNull() ?: throw Exception("Enter a valid stock quantity.")
                                val updates=mutableMapOf<String,Any>("name" to editName.trim(),"category" to editCategory.trim(),"description" to editDescription.trim(),"salePrice" to price,"quantity" to stock,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())
                                editPhoto?.let { uri -> val mime=context.contentResolver.getType(uri) ?: "image/jpeg";val bytes=context.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: throw Exception("Could not read selected picture.");if(bytes.isEmpty() || bytes.size>1024*1024) throw Exception("Picture must be between 1 byte and 1 MB.");val token=auth.currentUser?.getIdToken(false)?.await()?.token ?: throw Exception("Admin session expired.");val safe=editName.trim().replace(Regex("[^A-Za-z0-9_-]"),"_").take(50).ifBlank{"product"};updates["imageUrl"]=uploadProductImage(context,uri,safe,mime,bytes,token) }
                                db.collection("inventory").document(id).update(updates).await();message="Product updated successfully.";editingId=null;editPhoto=null;load("inventory")
                            } catch(e:Exception) { message="PRODUCT UPDATE FAILED: ${e.localizedMessage}" } }},modifier=Modifier.fillMaxWidth()) { Text("Save Product Changes") } }
                            item { TextButton(onClick={editingId=null;editPhoto=null}) { Text("Cancel") } }
                        }
                    }
                    if(tab=="Products") {
                        item { Text("Add Product",style=MaterialTheme.typography.titleLarge) }
                        item { OutlinedTextField(productName,{productName=it},label={Text("Product name")},modifier=Modifier.fillMaxWidth()) }
                        item {
                            Text("Category", style=MaterialTheme.typography.labelLarge, color=Color(0xFFB8D8E8))
                            Box(Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick={categoryExpanded=true},modifier=Modifier.fillMaxWidth()) {
                                    Text(category,modifier=Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown,null)
                                }
                                DropdownMenu(expanded=categoryExpanded,onDismissRequest={categoryExpanded=false}) {
                                    categoryOptions.forEach { option ->
                                        DropdownMenuItem(text={Text(option)},onClick={category=option;categoryExpanded=false})
                                    }
                                }
                            }
                        }
                        item { OutlinedTextField(description,{description=it},label={Text("Description")},modifier=Modifier.fillMaxWidth(),minLines=2) }
                        item { OutlinedTextField(purchasePrice,{purchasePrice=it},label={Text("Purchase price PKR (private)")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(salePrice,{salePrice=it},label={Text("Sale price PKR")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(quantity,{quantity=it},label={Text("Available quantity")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedButton(onClick={picker.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text(if(photo==null)"Choose Product Photo" else "Photo Selected")} }
                        item { Button(onClick={scope.launch { try {
                            if(user?.uid!=ADMIN_UID) throw Exception("Admin authorization required.")
                            if(productName.isBlank()||salePrice.toDoubleOrNull()==null) throw Exception("Enter product name and valid sale price.")
                            var imageUrl=""
                            photo?.let { uri ->
                                val mimeType = context.contentResolver.getType(uri) ?: "image/jpeg"
                                val extension = when (mimeType.lowercase()) {
                                    "image/png" -> "png"
                                    "image/webp" -> "webp"
                                    "image/gif" -> "gif"
                                    else -> "jpg"
                                }
                                val safeName = productName.trim().replace(Regex("[^A-Za-z0-9_-]"), "_").take(50).ifBlank { "product" }
                                val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                                    ?: throw Exception("Selected photo could not be read. Please choose the photo again.")
                                if (bytes.isEmpty()) throw Exception("Selected photo is empty. Please choose another photo.")
                                if (bytes.size > 1 * 1024 * 1024) throw Exception("Photo size must be 1 MB or less. Please choose a smaller photo.")
                                val idToken = auth.currentUser?.getIdToken(false)?.await()?.token
                                    ?: throw Exception("Admin sign-in expired. Please sign in again.")
                                imageUrl = uploadProductImage(context, uri, safeName, mimeType, bytes, idToken)
                                if (imageUrl.isBlank()) throw Exception("Photo upload finished but Firebase did not return its download URL.")
                            }
                            val productRef=db.collection("inventory").document()
                            db.runTransaction { tx ->
                                tx.set(productRef,mapOf("name" to productName.trim(),"productCode" to newProductCode(),"category" to category.trim(),"description" to description.trim(),"salePrice" to salePrice.toDouble(),"quantity" to (quantity.toIntOrNull()?:0),"imageUrl" to imageUrl,"isPublic" to true,"createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                                tx.set(db.collection("inventoryPrivate").document(productRef.id),mapOf("purchasePrice" to (purchasePrice.toDoubleOrNull()?:0.0),"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                            }.await()
                            message="Product saved.";productName="";description="";salePrice="";purchasePrice="";quantity="0";photo=null;load("inventory")
                        }catch(e:Exception){message="SAVE FAILED: ${e.localizedMessage}"} }},modifier=Modifier.fillMaxWidth()){Text("Save Product")} }
                    }
                    if(tab=="Flash Deals") {
                        item { Text("FLASH DEAL CONTROL",style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.ExtraBold) }
                        item {
                            Box(Modifier.fillMaxWidth()) {
                                OutlinedButton(onClick={flashProductMenu=true},modifier=Modifier.fillMaxWidth()) {
                                    Text(rows.firstOrNull { it.first==flashProductId }?.second?.get("name")?.toString() ?: "Choose product",modifier=Modifier.weight(1f))
                                    Icon(Icons.Default.ArrowDropDown,null)
                                }
                                DropdownMenu(expanded=flashProductMenu,onDismissRequest={flashProductMenu=false}) {
                                    rows.filter { it.second["name"] is String }.forEach { (pid,pdata) -> DropdownMenuItem(text={Text(pdata["name"].toString())},onClick={flashProductId=pid;flashProductMenu=false}) }
                                }
                            }
                        }
                        item { OutlinedTextField(flashDiscount,{flashDiscount=it.filter(Char::isDigit)},label={Text("Discount percentage")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(flashDays,{flashDays=it.filter(Char::isDigit)},label={Text("Duration in days")},modifier=Modifier.fillMaxWidth()) }
                        item { Button(onClick={scope.launch { try {
                            if(user?.uid!=ADMIN_UID) throw Exception("Admin authorization required")
                            val pid=flashProductId.ifBlank { throw Exception("Choose a product") }
                            val p=rows.firstOrNull { it.first==pid }?.second ?: throw Exception("Product not found; refresh inventory")
                            val pct=flashDiscount.toIntOrNull() ?: throw Exception("Enter discount percentage")
                            val days=flashDays.toIntOrNull() ?: throw Exception("Enter duration")
                            if(pct !in 1..90 || days !in 1..365) throw Exception("Discount 1-90%, duration 1-365 days")
                            val price=(p["salePrice"] as? Number)?.toDouble() ?: throw Exception("Product sale price missing")
                            val end=System.currentTimeMillis()+days.toLong()*86400000L
                            db.collection("inventory").document(pid).update(mapOf("flashDealActive" to true,"flashDealDiscountPercent" to pct,"flashDealOriginalPrice" to price,"flashDealPrice" to price*(100-pct)/100.0,"flashDealStartsAt" to com.google.firebase.Timestamp.now(),"flashDealEndsAt" to com.google.firebase.Timestamp(java.util.Date(end)),"flashDealUpdatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())).await()
                            message="Flash deal activated for "+days+" day(s)."
                        } catch(e:Exception) { message="FLASH DEAL ERROR: "+e.localizedMessage } }},modifier=Modifier.fillMaxWidth()) { Text("Activate Flash Deal") } }
                        items(rows.filter { it.second["flashDealActive"]==true }) { (pid,pdata) ->
                            val expires=(pdata["flashDealEndsAt"] as? com.google.firebase.Timestamp)?.toDate()?.time ?: 0L
                            val expired=expires>0L && expires<=System.currentTimeMillis()
                            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(5.dp)) {
                                Text(pdata["name"]?.toString() ?: pid,fontWeight=FontWeight.Bold)
                                Text((pdata["flashDealDiscountPercent"] ?: 0).toString()+"% off • "+if(expired) "Expired" else "Active until "+java.text.DateFormat.getDateTimeInstance().format(java.util.Date(expires)))
                                OutlinedButton(onClick={scope.launch { try { db.collection("inventory").document(pid).update(mapOf("flashDealActive" to false,"flashDealRemovedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())).await();message="Flash deal removed";load("inventory") }catch(e:Exception){message="REMOVE FAILED: "+e.localizedMessage} }}) { Text("Remove deal") }
                            } }
                        }
                    }
                    if(tab=="UC Rates") {
                        item { Text("Manage PUBG UC Prices",style=MaterialTheme.typography.titleLarge) }
                        items(rows) { (id,data) ->
                            var price by remember(id) { mutableStateOf(data["price"]?.toString() ?: "") }
                            var active by remember(id) { mutableStateOf(data["active"]==true) }
                            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                Text("${data["ucAmount"] ?: id} UC",style=MaterialTheme.typography.titleMedium)
                                OutlinedTextField(price,{price=it},label={Text("Price PKR")},modifier=Modifier.fillMaxWidth())
                                Row { Checkbox(checked=active,onCheckedChange={active=it}); Text("Available to customers") }
                                Button(onClick={scope.launch { try { if(user?.uid!=ADMIN_UID) throw Exception("Unauthorized"); val amount=(data["ucAmount"] as? Number)?.toInt() ?: id.toInt(); val value=price.toIntOrNull() ?: 0; if(active && value<=0) throw Exception("Enter a valid price."); db.collection("pubgPackages").document(id).set(mapOf("ucAmount" to amount,"price" to value,"active" to active,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),"updatedBy" to ADMIN_UID),com.google.firebase.firestore.SetOptions.merge()).await(); message="UC price saved." }catch(e:Exception){message="UC PRICE ERROR: ${e.localizedMessage}"} }}) { Text("Save UC Price") }
                            } }
                        }
                    }
                    if(tab=="Orders"||tab=="Pending Orders"||tab=="Repair & Services"||tab=="PUBG UC"||tab=="History"||tab=="Customers"||tab=="Revenue") {
                        item { Button(onClick={load(when(tab){"Orders"->"orders";"Pending Orders"->"Pending Orders";"Repair & Services"->"repairRequests";"PUBG UC"->"pubgRequests";"History"->"History";else->"orders"})}){Text("Refresh")} }
                        items(rows) { (id,data) ->
                            val current=data["status"]?.toString() ?: "New"
                            val orderLineItems = remember(id) { mutableStateOf(listOf<Map<String,Any>>()) }
                            LaunchedEffect(id) {
                                if (tab == "Orders" || data["_recordType"] == "Order") {
                                    try {
                                        val rawItems = listOf("items","cartItems","products","orderItems").firstNotNullOfOrNull { key -> data[key] as? List<*> }.orEmpty()
                                        val resolved = rawItems.mapNotNull { raw ->
                                            val item = (raw as? Map<*,*>)?.entries?.associate { it.key.toString() to (it.value ?: "") }.orEmpty()
                                            if (item.isEmpty()) return@mapNotNull null
                                            val productId = (item["itemId"] ?: item["productId"] ?: item["inventoryId"] ?: item["id"])?.toString().orEmpty()
                                            val productName = (item["productName"] ?: item["name"] ?: item["title"])?.toString().orEmpty()
                                            val productData = if (productId.isNotBlank()) {
                                                db.collection("inventory").document(productId).get().await().data.orEmpty()
                                            } else if (productName.isNotBlank()) {
                                                db.collection("inventory").whereEqualTo("name", productName).limit(1).get().await().documents.firstOrNull()?.data.orEmpty()
                                            } else emptyMap()
                                            productData + item
                                        }
                                        orderLineItems.value = resolved
                                    } catch (_: Exception) { orderLineItems.value = emptyList() }
                                }
                            }
                            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                Text("${data["_recordType"] ?: tab.dropLast(1)}: $id",style=MaterialTheme.typography.titleSmall)
                                Text("Customer: ${data["customerName"] ?: data["name"] ?: "—"}")
                                Text("Phone: ${data["phone"] ?: "—"}")
                                Text("Details: ${data["issue"] ?: data["total"] ?: data["ucAmount"] ?: "—"}")
                                if ((tab == "Orders" || data["_recordType"] == "Order") && orderLineItems.value.isNotEmpty()) {
                                    Text("ORDERED PRODUCTS",color=Color(0xFF55DFF4),fontWeight=FontWeight.ExtraBold,style=MaterialTheme.typography.labelMedium)
                                    orderLineItems.value.forEach { product ->
                                        Row(Modifier.fillMaxWidth().background(Color(0xFF102E42),RoundedCornerShape(12.dp)).padding(8.dp),verticalAlignment=androidx.compose.ui.Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)) {
                                            AdminProductImage(product["imageUrl"]?.toString().orEmpty(),Modifier.size(68.dp))
                                            Column(Modifier.weight(1f),verticalArrangement=Arrangement.spacedBy(3.dp)) {
                                                Text((product["name"] ?: product["productName"] ?: product["title"] ?: "Product").toString(),color=Color.White,fontWeight=FontWeight.Bold)
                                                Text("Product Code: ${product["productCode"] ?: "Not found"}",color=Color(0xFF55DFF4),fontWeight=FontWeight.Bold,style=MaterialTheme.typography.labelSmall)
                                                Text("Qty: ${product["quantity"] ?: product["qty"] ?: "—"}",color=Color(0xFFB9D7E4),style=MaterialTheme.typography.bodySmall)
                                            }
                                        }
                                    }
                                }
                                Text("Status: $current")
                                if(tab!="History") {
                                val collectionName=when(tab){"Orders"->"orders";"Repair & Services"->"repairRequests";"PUBG UC"->"pubgRequests";else->data["_recordType"]?.toString()?.let { when(it){"Repair"->"repairRequests";"PUBG UC"->"pubgRequests";else->"orders"} } ?: "orders"}
                                val paymentMethod=data["paymentMethod"]?.toString()?.lowercase().orEmpty()
                                val paymentStatus=data["paymentStatus"]?.toString().orEmpty()
                                val needsVerification=(paymentMethod=="easypaisa" || paymentMethod=="jazzcash" || paymentStatus.contains("pending verification",true) || (paymentStatus.contains("pending",true) && data["receiptImage"]!=null))
                                if(needsVerification) {
                                    Card(Modifier.fillMaxWidth(),colors=CardDefaults.cardColors(containerColor=Color(0xFF3A2B08))) {
                                        Column(Modifier.padding(10.dp),verticalArrangement=Arrangement.spacedBy(7.dp)) {
                                            Text("ONLINE PAYMENT • ${paymentStatus.ifBlank { "Verification Required" }}",color=Color(0xFFFFD166),fontWeight=FontWeight.Bold)
                                            val slip=data["receiptImage"]?.toString().orEmpty()
                                            if(slip.isNotBlank()) PaymentSlipPreview(slip) else Text("Payment slip missing — do not approve.",color=Color(0xFFFFD166))
                                            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                                                Button(onClick={scope.launch { try {
                                                    if(user?.uid!=ADMIN_UID) throw Exception("Unauthorized")
                                                    val approved=mapOf("paymentStatus" to "Verified","paymentVerifiedBy" to ADMIN_UID,"paymentVerifiedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),"status" to "Payment Verified","adminStatusUpdated" to true,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())
                                                    db.collection(collectionName).document(id).update(approved).await()
                                                    if(tab=="Orders") db.collection("publicOrderStatus").document(id).set(mapOf("status" to "Payment Verified","adminStatusUpdated" to true,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()),com.google.firebase.firestore.SetOptions.merge()).await()
                                                    message="Payment verified. Order can now be processed.";load(collectionName)
                                                }catch(e:Exception){message="PAYMENT APPROVAL FAILED: ${e.localizedMessage}"} }},enabled=paymentStatus!="Verified",modifier=Modifier.weight(1f),colors=ButtonDefaults.buttonColors(containerColor=Color(0xFF087F54))){Text("Approve Slip")}
                                                OutlinedButton(onClick={scope.launch { try {
                                                    if(user?.uid!=ADMIN_UID) throw Exception("Unauthorized")
                                                    val rejected=mapOf("paymentStatus" to "Rejected","paymentRejectedBy" to ADMIN_UID,"paymentRejectedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),"status" to "Payment Rejected","adminStatusUpdated" to true,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())
                                                    db.collection(collectionName).document(id).update(rejected).await()
                                                    if(tab=="Orders") db.collection("publicOrderStatus").document(id).set(mapOf("status" to "Payment Rejected","adminStatusUpdated" to true,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()),com.google.firebase.firestore.SetOptions.merge()).await()
                                                    message="Payment rejected. Processing remains blocked.";load(collectionName)
                                                }catch(e:Exception){message="PAYMENT REJECTION FAILED: ${e.localizedMessage}"} }},enabled=paymentStatus!="Rejected",modifier=Modifier.weight(1f)){Text("Reject")}
                                            }
                                        }
                                    }
                                }
                                val statuses=when(collectionName) {
                                    "repairRequests" -> listOf("Pending","Request Confirmed","Diagnosis In Progress","Waiting for Customer Approval","In Progress","Waiting for Parts","Repair Completed","Ready for Pickup","Delivered","Completed","Cancelled")
                                    "pubgRequests" -> listOf("Pending","Payment Verified","Processing","UC Sent","Completed","Payment Rejected","Cancelled")
                                    else -> listOf("Pending","Order Placed","Order Confirmed","Order Processed","In Progress","Ready to Ship","Shipped","Out for Delivery","Delivered","Completed","Cancelled","Refund Initiated","Refunded")
                                }
                                var newStatus by remember(id) { mutableStateOf(current) }
                                var statusMenu by remember(id) { mutableStateOf(false) }
                                Box {
                                    OutlinedButton(onClick={statusMenu=true},modifier=Modifier.fillMaxWidth()) { Text("Update Status: $newStatus");Icon(Icons.Default.ArrowDropDown,null) }
                                    DropdownMenu(expanded=statusMenu,onDismissRequest={statusMenu=false}) {
                                        statuses.forEach { option -> DropdownMenuItem(text={Text(option)},onClick={newStatus=option;statusMenu=false}) }
                                    }
                                }
                                Button(onClick={scope.launch { try {
                                    if(user?.uid!=ADMIN_UID) throw Exception("Unauthorized")
                                    val verified=paymentStatus.equals("Verified",true) || paymentMethod=="cod" || paymentStatus.equals("Cash on Delivery",true) || (paymentStatus.isBlank() && data["receiptImage"]==null)
                                    if(needsVerification && !verified && newStatus !in listOf("Payment Rejected","Cancelled")) throw Exception("Approve the uploaded payment slip before processing.")
                                    val update=mapOf("status" to newStatus,"adminStatusUpdated" to true,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp(),"statusTimeline" to com.google.firebase.firestore.FieldValue.arrayUnion(mapOf("status" to newStatus,"updatedAt" to System.currentTimeMillis(),"updatedBy" to ADMIN_UID)))
                                    db.collection(collectionName).document(id).update(update).await()
                                    if(collectionName=="orders") db.collection("publicOrderStatus").document(id).set(mapOf("status" to newStatus,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()),com.google.firebase.firestore.SetOptions.merge()).await()
                                    if(collectionName=="repairRequests") db.collection("publicRepairStatus").document(id).set(mapOf("status" to newStatus,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()),com.google.firebase.firestore.SetOptions.merge()).await()
                                    if(collectionName=="pubgRequests") db.collection("publicPubgStatus").document(id).set(mapOf("status" to newStatus,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()),com.google.firebase.firestore.SetOptions.merge()).await()
                                    message="Status updated: $newStatus";load(collectionName)
                                }catch(e:Exception){message="UPDATE FAILED: ${e.localizedMessage}"} }},enabled=!(needsVerification && !paymentStatus.equals("Verified",true) && newStatus !in listOf("Payment Rejected","Cancelled")),modifier=Modifier.fillMaxWidth()){Text("Save Status")}
                                }
                            } }
                        }
                    }
                }
                if(message.isNotBlank()) item { Text(message,color=MaterialTheme.colorScheme.primary) }
            }
        }
    }
}

private fun showAdminOrderNotification(context: Context, orderId: String, customer: String, kind: String = "Order") {
    val channelId = "buzdar_admin_orders"
    val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) manager.createNotificationChannel(NotificationChannel(channelId, "New Customer Orders", NotificationManager.IMPORTANCE_HIGH).apply { description = "Alerts for newly received customer orders." })
    val notification = NotificationCompat.Builder(context, channelId)
        .setSmallIcon(android.R.drawable.ic_dialog_info)
        .setContentTitle("New BUZDAR NEXORA " + kind)
        .setContentText(kind + " #" + orderId.take(8) + " • " + customer)
        .setStyle(NotificationCompat.BigTextStyle().bigText("A new customer request has arrived. " + kind + " #" + orderId.take(8) + " • " + customer))
        .setPriority(NotificationCompat.PRIORITY_HIGH).setAutoCancel(true).build()
    try { NotificationManagerCompat.from(context).notify(orderId.hashCode(), notification) } catch (_: SecurityException) { }
}

@Composable
private fun AdminProductImage(url: String, modifier: Modifier = Modifier) {
    val bitmap by produceState<androidx.compose.ui.graphics.ImageBitmap?>(initialValue = null, key1 = url) {
        value = if (url.isBlank()) null else withContext(Dispatchers.IO) {
            try {
                val connection = (URL(url).openConnection() as HttpURLConnection).apply {
                    connectTimeout = 12000
                    readTimeout = 12000
                    doInput = true
                }
                val decoded = connection.inputStream.use { BitmapFactory.decodeStream(it) }
                connection.disconnect()
                decoded?.asImageBitmap()
            } catch (_: Exception) { null }
        }
    }
    Box(modifier.background(Color(0xFF183B50),RoundedCornerShape(12.dp)),contentAlignment=androidx.compose.ui.Alignment.Center) {
        if (bitmap != null) Image(bitmap=bitmap!!,contentDescription="Product image",modifier=Modifier.fillMaxSize(),contentScale=androidx.compose.ui.layout.ContentScale.Crop)
        else Icon(Icons.Default.Inventory2,null,tint=Color(0xFF7DDFFF),modifier=Modifier.size(30.dp))
    }
}

@Composable
private fun PaymentSlipPreview(raw: String) {
    val bitmap = remember(raw) {
        try {
            val encoded = raw.substringAfter("base64,", raw).replace(Regex("\\s"), "")
            val bytes = Base64.decode(encoded, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) { null }
    }
    if(bitmap != null) {
        Image(bitmap=bitmap,contentDescription="Customer uploaded payment slip",modifier=Modifier.fillMaxWidth().heightIn(max=260.dp),contentScale=androidx.compose.ui.layout.ContentScale.Fit)
    } else {
        Text("Uploaded slip could not be previewed. Verify manually before approval.",color=Color(0xFFFFD166))
    }
}

// Native APK build trigger: predefined product category dropdown is included above.


private suspend fun uploadProductImage(
    context: android.content.Context,
    uri: Uri,
    safeName: String,
    mimeType: String,
    bytes: ByteArray,
    idToken: String
): String = withContext(Dispatchers.IO) {
    val authConnection = (URL("https://buzdar-imagekit-signer.vercel.app/api/imagekit-auth").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        connectTimeout = 20000
        readTimeout = 20000
        setRequestProperty("Authorization", "Bearer $idToken")
        setRequestProperty("Accept", "application/json")
    }
    val authCode = try { authConnection.responseCode } catch (e: Exception) {
        authConnection.disconnect()
        throw Exception("Could not contact secure image service: ${e.localizedMessage}")
    }
    val authBody = (if (authCode in 200..299) authConnection.inputStream else authConnection.errorStream)
        ?.bufferedReader()?.use { it.readText() }.orEmpty()
    authConnection.disconnect()
    if (authCode !in 200..299) {
        val reason = try { JSONObject(authBody).optString("error", "Secure image service error ($authCode).") } catch (_: Exception) { "Secure image service error ($authCode)." }
        throw Exception(reason)
    }
    val auth = JSONObject(authBody)
    val token = auth.optString("token")
    val expire = auth.optLong("expire")
    val signature = auth.optString("signature")
    val publicKey = auth.optString("publicKey")
    if (token.isBlank() || signature.isBlank() || publicKey.isBlank() || expire <= 0L) {
        throw Exception("Secure image service returned incomplete upload credentials.")
    }
    val boundary = "----BuzdarNexora${UUID.randomUUID().toString().replace("-", "")}"
    val upload = (URL("https://upload.imagekit.io/api/v1/files/upload").openConnection() as HttpURLConnection).apply {
        requestMethod = "POST"
        doOutput = true
        connectTimeout = 30000
        readTimeout = 60000
        setRequestProperty("Content-Type", "multipart/form-data; boundary=$boundary")
        setRequestProperty("Accept", "application/json")
    }
    upload.outputStream.buffered().use { out ->
        fun field(name: String, value: String) {
            out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
            out.write("Content-Disposition: form-data; name=\"$name\"\r\n\r\n".toByteArray(Charsets.UTF_8))
            out.write(value.toByteArray(Charsets.UTF_8))
            out.write("\r\n".toByteArray(Charsets.UTF_8))
        }
        field("publicKey", publicKey)
        field("token", token)
        field("expire", expire.toString())
        field("signature", signature)
        field("fileName", "${safeName}_${UUID.randomUUID()}.jpg")
        out.write("--$boundary\r\n".toByteArray(Charsets.UTF_8))
        out.write("Content-Disposition: form-data; name=\"file\"; filename=\"product.jpg\"\r\n".toByteArray(Charsets.UTF_8))
        out.write("Content-Type: $mimeType\r\n\r\n".toByteArray(Charsets.UTF_8))
        out.write(bytes)
        out.write("\r\n--$boundary--\r\n".toByteArray(Charsets.UTF_8))
    }
    val uploadCode = upload.responseCode
    val uploadBody = (if (uploadCode in 200..299) upload.inputStream else upload.errorStream)
        ?.bufferedReader()?.use { it.readText() }.orEmpty()
    upload.disconnect()
    if (uploadCode !in 200..299) {
        val reason = try { JSONObject(uploadBody).optString("message", "ImageKit upload failed ($uploadCode).") } catch (_: Exception) { "ImageKit upload failed ($uploadCode)." }
        throw Exception(reason)
    }
    val imageUrl = JSONObject(uploadBody).optString("url")
    if (imageUrl.isBlank()) throw Exception("ImageKit uploaded the photo but returned no image URL.")
    imageUrl
}

// Native Admin build trigger: include the Pending Orders and Flash Deals feature branch in the APK.
