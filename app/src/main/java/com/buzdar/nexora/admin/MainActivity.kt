package com.buzdar.nexora.admin

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import android.net.Uri
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.storage.FirebaseStorage
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

private const val ADMIN_UID = "xo2uu4HMFWSIeetnON02Pb2aopY2"
private fun initFirebase(activity: ComponentActivity) {
    if (FirebaseApp.getApps(activity).isEmpty()) {
        val options = FirebaseOptions.Builder()
            .setApiKey("AIzaSyDq_YkWpKOtqiazUSqdOXVSgKXLiCszacA")
            .setApplicationId("1:395641776954:web:50872160939e777fcb7e03")
            .setProjectId("buzdar-customer-service")
            .setStorageBucket("buzdar-customer-service.firebasestorage.app")
            .build()
        FirebaseApp.initializeApp(activity, options)
    }
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        initFirebase(this)
        setContent { NexoraAdminApp() }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun NexoraAdminApp() {
    val auth = remember { FirebaseAuth.getInstance() }
    val db = remember { FirebaseFirestore.getInstance() }
    val storage = remember { FirebaseStorage.getInstance() }
    val scope = rememberCoroutineScope()
    var user by remember { mutableStateOf(auth.currentUser) }
    var allowed by remember { mutableStateOf(user?.uid == ADMIN_UID) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var tab by remember { mutableStateOf("Dashboard") }
    var message by remember { mutableStateOf("") }
    var dashboardSummary by remember { mutableStateOf("Loading dashboard totals…") }
    var rows by remember { mutableStateOf(listOf<Pair<String,Map<String,Any>>>()) }
    var productName by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Computer Accessories") }
    var salePrice by remember { mutableStateOf("") }
    var purchasePrice by remember { mutableStateOf("") }
    var quantity by remember { mutableStateOf("0") }
    var description by remember { mutableStateOf("") }
    var photo by remember { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { photo = it }

    fun load(collection: String) {
        db.collection(collection).get().addOnSuccessListener { snap ->
            rows = snap.documents.map { it.id to it.data.orEmpty() }.filter { tab!="History" || it.second["status"]?.toString()?.equals("Completed",true)==true }
            message = if(rows.isEmpty()) "No records found." else ""
        }.addOnFailureListener { message = "FIRESTORE ERROR: ${it.localizedMessage}" }
    }
    LaunchedEffect(allowed, tab) {
        if (allowed && tab == "Dashboard") {
            dashboardSummary = "Loading dashboard totals…"
            try {
                val orders = db.collection("orders").get().await()
                val repairs = db.collection("repairRequests").get().await()
                val products = db.collection("inventory").get().await()
                val pubg = db.collection("pubgRequests").get().await()
                val activeOrders = orders.documents.count { it.getString("status")?.equals("Completed", true) != true }
                val activeRepairs = repairs.documents.count { it.getString("status")?.equals("Completed", true) != true }
                dashboardSummary = "Active Orders: $activeOrders   •   Repairs: $activeRepairs   •   Products: ${products.size()}   •   PUBG Requests: ${pubg.size()}"
            } catch (e: Exception) { dashboardSummary = "Dashboard totals unavailable: ${e.localizedMessage}" }
        }
    }
    MaterialTheme(colorScheme = darkColorScheme(primary = androidx.compose.ui.graphics.Color(0xFF22D3EE), secondary = androidx.compose.ui.graphics.Color(0xFF06B6D4), tertiary = androidx.compose.ui.graphics.Color(0xFF67E8F9), background = androidx.compose.ui.graphics.Color(0xFF071722), surface = androidx.compose.ui.graphics.Color(0xFF102A38))) {
        Scaffold(topBar = { TopAppBar(title={Text("BUZDAR NEXORA ADMIN")},actions={ if(allowed) IconButton(onClick={auth.signOut();user=null;allowed=false}){Icon(Icons.Default.Logout,"Sign out")} }) }) { padding ->
            LazyColumn(Modifier.fillMaxSize().padding(padding).padding(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp)) {
                if (!allowed) {
                    item { Text("Admin Secure Login",style=MaterialTheme.typography.headlineSmall) }
                    item { OutlinedTextField(email,{email=it},label={Text("Admin email")},modifier=Modifier.fillMaxWidth()) }
                    item { OutlinedTextField(password,{password=it},label={Text("Password")},modifier=Modifier.fillMaxWidth()) }
                    item { Button(onClick={scope.launch { try { val result=auth.signInWithEmailAndPassword(email.trim(),password).await();user=result.user;allowed=result.user?.uid==ADMIN_UID;if(!allowed){auth.signOut();message="Access denied: this account is not the authorized admin."}else message="Admin access granted." }catch(e:Exception){message="LOGIN FAILED: ${e.localizedMessage}"} }},modifier=Modifier.fillMaxWidth()){Text("Sign In")} }
                    item { Text("Only the authorized Buzdar Admin account can access this app.") }
                } else {
                    item { Text("Admin Dashboard",style=MaterialTheme.typography.headlineSmall) }
                    item { Text("Signed in: ${user?.email ?: "Admin"}") }
                    item { Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)) { listOf("Dashboard","Products","Orders","Repairs","PUBG","UC Rates","History").forEach { t -> FilterChip(selected=tab==t,onClick={tab=t;when(t){"Products"->load("inventory");"Orders"->load("orders");"Repairs"->load("repairRequests");"PUBG"->load("pubgRequests");"UC Rates"->load("pubgPackages");"History"->{load("orders")};else->message=""}},label={Text(t)}) } } }
                    if(tab=="Dashboard") {
                        item { Text(dashboardSummary, style=MaterialTheme.typography.titleMedium) }
                        item { Button(onClick={load("orders")},modifier=Modifier.fillMaxWidth()){Text("Load Orders")} }
                        item { Button(onClick={load("repairRequests")},modifier=Modifier.fillMaxWidth()){Text("Load Repair Requests")} }
                        item { Button(onClick={load("inventory")},modifier=Modifier.fillMaxWidth()){Text("Manage Products")} }
                        item { Text("Existing Firebase data is connected to the BUZDAR NEXORA project.") }
                    }
                    if(tab=="Products") {
                        item { Text("Add Product",style=MaterialTheme.typography.titleLarge) }
                        item { OutlinedTextField(productName,{productName=it},label={Text("Product name")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(category,{category=it},label={Text("Category")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(description,{description=it},label={Text("Description")},modifier=Modifier.fillMaxWidth(),minLines=2) }
                        item { OutlinedTextField(purchasePrice,{purchasePrice=it},label={Text("Purchase price PKR (private)")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(salePrice,{salePrice=it},label={Text("Sale price PKR")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedTextField(quantity,{quantity=it},label={Text("Available quantity")},modifier=Modifier.fillMaxWidth()) }
                        item { OutlinedButton(onClick={picker.launch("image/*")},modifier=Modifier.fillMaxWidth()){Text(if(photo==null)"Choose Product Photo" else "Photo Selected")} }
                        item { Button(onClick={scope.launch { try {
                            if(user?.uid!=ADMIN_UID) throw Exception("Admin authorization required.")
                            if(productName.isBlank()||salePrice.toDoubleOrNull()==null) throw Exception("Enter product name and valid sale price.")
                            var imageUrl=""
                            photo?.let { uri -> val ref=storage.reference.child("product-images/${System.currentTimeMillis()}_${productName.replace(Regex("[^A-Za-z0-9]"),"_")}.jpg");ref.putFile(uri).await();imageUrl=ref.downloadUrl.await().toString() }
                            val productRef=db.collection("inventory").document()
                            db.runTransaction { tx ->
                                tx.set(productRef,mapOf("name" to productName.trim(),"category" to category.trim(),"description" to description.trim(),"salePrice" to salePrice.toDouble(),"quantity" to (quantity.toIntOrNull()?:0),"imageUrl" to imageUrl,"isPublic" to true,"createdAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                                tx.set(db.collection("inventoryPrivate").document(productRef.id),mapOf("purchasePrice" to (purchasePrice.toDoubleOrNull()?:0.0),"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp()))
                            }.await()
                            message="Product saved.";productName="";description="";salePrice="";purchasePrice="";quantity="0";photo=null;load("inventory")
                        }catch(e:Exception){message="SAVE FAILED: ${e.localizedMessage}"} }},modifier=Modifier.fillMaxWidth()){Text("Save Product")} }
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
                    if(tab=="Orders"||tab=="Repairs"||tab=="PUBG"||tab=="History") {
                        item { Button(onClick={load(when(tab){"Orders"->"orders";"Repairs"->"repairRequests";"PUBG"->"pubgRequests";else->"orders"})}){Text("Refresh")} }
                        items(rows) { (id,data) ->
                            val current=data["status"]?.toString() ?: "New"
                            Card(Modifier.fillMaxWidth()) { Column(Modifier.padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)) {
                                Text("${tab.dropLast(1)}: $id",style=MaterialTheme.typography.titleSmall)
                                Text("Customer: ${data["customerName"] ?: data["name"] ?: "—"}")
                                Text("Phone: ${data["phone"] ?: "—"}")
                                Text("Details: ${data["issue"] ?: data["total"] ?: data["ucAmount"] ?: "—"}")
                                Text("Status: $current")
                                var newStatus by remember(id) { mutableStateOf(current) }
                                OutlinedTextField(newStatus,{newStatus=it},label={Text("New status")},modifier=Modifier.fillMaxWidth())
                                Button(onClick={scope.launch { try { if(user?.uid!=ADMIN_UID) throw Exception("Unauthorized");db.collection(when(tab){"Orders"->"orders";"Repairs"->"repairRequests";"PUBG"->"pubgRequests";else->"orders"}).document(id).update(mapOf("status" to newStatus,"updatedAt" to com.google.firebase.firestore.FieldValue.serverTimestamp())).await();message="Status updated.";load(when(tab){"Orders"->"orders";"Repairs"->"repairRequests";"PUBG"->"pubgRequests";else->"orders"}) }catch(e:Exception){message="UPDATE FAILED: ${e.localizedMessage}"} }}){Text("Save Status")}
                            } }
                        }
                    }
                }
                if(message.isNotBlank()) item { Text(message,color=MaterialTheme.colorScheme.primary) }
            }
        }
    }
}
