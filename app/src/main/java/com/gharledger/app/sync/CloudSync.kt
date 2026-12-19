package com.gharledger.app.sync

import android.app.Application
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import com.gharledger.app.BuildConfig
import com.gharledger.app.data.AppDatabase
import com.gharledger.app.data.LedgerRepository
import com.gharledger.app.data.Prefs
import com.gharledger.app.data.SyncStatus
import com.gharledger.app.data.TransactionEntity
import com.gharledger.app.domain.MergePolicy
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseNetworkException
import com.google.firebase.FirebaseOptions
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException
import com.google.firebase.auth.FirebaseAuthInvalidUserException
import com.google.firebase.auth.FirebaseAuthUserCollisionException
import com.google.firebase.auth.FirebaseAuthWeakPasswordException
import com.google.firebase.auth.UserProfileChangeRequest
import com.google.firebase.firestore.DocumentChange
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.MetadataChanges
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.tasks.await
import java.security.SecureRandom
import java.util.Date
import java.util.concurrent.ConcurrentHashMap

enum class SyncPhase { OFF, NEEDS_RESTART, SIGNED_OUT, NO_HOUSEHOLD, SYNCING, SYNCED, OFFLINE, ERROR }

data class SyncState(
    val configured: Boolean = false,
    val builtInConfig: Boolean = false,
    val projectId: String? = null,
    val needsRestart: Boolean = false,
    val email: String? = null,
    val userName: String? = null,
    val householdId: String? = null,
    val householdName: String? = null,
    val online: Boolean = true,
    val uploading: Int = 0,
    val lastSyncAt: Long = 0L,
    val error: String? = null,
    val busy: Boolean = false,
) {
    val phase: SyncPhase
        get() = when {
            needsRestart -> SyncPhase.NEEDS_RESTART
            !configured -> SyncPhase.OFF
            email == null -> SyncPhase.SIGNED_OUT
            householdId == null -> SyncPhase.NO_HOUSEHOLD
            error != null -> SyncPhase.ERROR
            !online -> SyncPhase.OFFLINE
            uploading > 0 -> SyncPhase.SYNCING
            else -> SyncPhase.SYNCED
        }
    val active: Boolean get() = configured && email != null && householdId != null
}

/**
 * OPTIONAL two-phone synchronisation through Firebase (free Spark plan).
 *
 * The app never depends on this class to work: if Firebase is not configured,
 * every method is a no-op and all data stays in the local Room database.
 *
 * Data model in Firestore:
 *   users/{uid}                               -> { householdId }
 *   households/{hid}                          -> { name, ownerUid }
 *   households/{hid}/members/{uid}            -> membership (checked by security rules)
 *   households/{hid}/transactions/{txId}      -> one document per transaction
 *   invites/{code}                            -> { householdId, expiresAt }
 */
class CloudSync(
    private val app: Application,
    private val db: AppDatabase,
    private val prefs: Prefs,
    private val repo: LedgerRepository,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(SyncState(lastSyncAt = prefs.lastSyncAt))
    val state: StateFlow<SyncState> = _state.asStateFlow()

    private var firebaseApp: FirebaseApp? = null
    private var listener: ListenerRegistration? = null
    private val mergeMutex = Mutex()
    private val inFlight: MutableSet<String> = ConcurrentHashMap.newKeySet()

    private val auth: FirebaseAuth? get() = firebaseApp?.let { FirebaseAuth.getInstance(it) }
    private val firestore: FirebaseFirestore? get() = firebaseApp?.let { FirebaseFirestore.getInstance(it) }

    // ------------------------------------------------------------------ setup

    fun start() {
        registerConnectivity()
        initFirebase()
        scope.launch { repo.localChanges.collect { pushPending() } }
    }

    fun builtInConfig(): FirebaseConfig? =
        FirebaseConfig(BuildConfig.FIREBASE_API_KEY, BuildConfig.FIREBASE_APP_ID, BuildConfig.FIREBASE_PROJECT_ID)
            .takeIf { it.isValid }

    private fun activeConfig(): FirebaseConfig? = prefs.firebaseConfig ?: builtInConfig()

    private fun initFirebase() {
        val cfg = activeConfig()
        if (cfg == null) {
            _state.update { it.copy(configured = false, projectId = null) }
            return
        }
        try {
            val existing = FirebaseApp.getApps(app).firstOrNull { it.name == FirebaseApp.DEFAULT_APP_NAME }
            val fa = existing ?: FirebaseApp.initializeApp(
                app,
                FirebaseOptions.Builder()
                    .setApiKey(cfg.apiKey)
                    .setApplicationId(cfg.appId)
                    .setProjectId(cfg.projectId)
                    .build()
            )
            if (fa.options.projectId != cfg.projectId || fa.options.applicationId != cfg.appId) {
                _state.update { it.copy(configured = true, needsRestart = true) }
                return
            }
            firebaseApp = fa
            _state.update {
                it.copy(
                    configured = true,
                    builtInConfig = prefs.firebaseConfig == null,
                    projectId = cfg.projectId,
                    error = null,
                )
            }
            val user = FirebaseAuth.getInstance(fa).currentUser
            if (user != null) {
                _state.update { it.copy(email = user.email, userName = user.displayName) }
                val hid = prefs.householdId
                if (hid != null) {
                    _state.update { it.copy(householdId = hid, householdName = prefs.householdName) }
                    startListening(hid)
                    pushPending()
                } else {
                    scope.launch { runCatching { restoreHouseholdFromCloud() } }
                }
            }
        } catch (e: Exception) {
            _state.update { it.copy(configured = false, error = "Could not start Firebase: ${e.message}") }
        }
    }

    /** Saves config from google-services.json (or typed manually). Applies immediately if possible. */
    fun applyConfig(cfg: FirebaseConfig) {
        prefs.firebaseConfig = cfg
        if (firebaseApp == null) {
            initFirebase()
        } else {
            val o = firebaseApp!!.options
            if (o.projectId != cfg.projectId || o.applicationId != cfg.appId) {
                _state.update { it.copy(needsRestart = true) }
            }
        }
    }

    /** Turns cloud sync off on this phone. Local data is kept. */
    fun disconnect() {
        stopListening()
        runCatching { auth?.signOut() }
        prefs.householdId = null
        prefs.householdName = null
        prefs.userId = null
        val hadApp = firebaseApp != null
        prefs.firebaseConfig = null
        _state.update {
            SyncState(
                configured = hadApp && builtInConfig() != null,
                needsRestart = hadApp && builtInConfig() == null,
                lastSyncAt = it.lastSyncAt,
                online = it.online,
            )
        }
    }

    // ------------------------------------------------------------------ accounts

    suspend fun signUp(name: String, email: String, password: String): Result<Unit> = op {
        val a = requireAuth()
        val result = a.createUserWithEmailAndPassword(email.trim(), password).await()
        val user = result.user ?: error("Account could not be created.")
        if (name.isNotBlank()) {
            user.updateProfile(UserProfileChangeRequest.Builder().setDisplayName(name.trim()).build()).await()
            prefs.setDisplayName(name)
        }
        afterSignIn()
    }

    suspend fun signIn(email: String, password: String): Result<Unit> = op {
        val a = requireAuth()
        a.signInWithEmailAndPassword(email.trim(), password).await()
        afterSignIn()
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> = op {
        requireAuth().sendPasswordResetEmail(email.trim()).await()
    }

    fun signOut() {
        stopListening()
        runCatching { auth?.signOut() }
        prefs.householdId = null
        prefs.householdName = null
        prefs.userId = null
        _state.update { it.copy(email = null, userName = null, householdId = null, householdName = null, error = null) }
    }

    private suspend fun afterSignIn() {
        val user = requireAuth().currentUser ?: error("Sign-in failed.")
        prefs.userId = user.uid
        if (prefs.displayName.value.isBlank() && !user.displayName.isNullOrBlank()) {
            prefs.setDisplayName(user.displayName!!)
        }
        _state.update { it.copy(email = user.email, userName = user.displayName, error = null) }
        restoreHouseholdFromCloud()
    }

    /** If this account already belongs to a household (e.g. after reinstalling), reconnect to it. */
    private suspend fun restoreHouseholdFromCloud() {
        val fs = requireFirestore()
        val uid = requireAuth().currentUser?.uid ?: return
        val userDoc = fs.collection("users").document(uid).get().await()
        val hid = userDoc.getString("householdId") ?: return
        val member = fs.collection("households").document(hid).collection("members").document(uid).get().await()
        if (!member.exists()) return
        val house = fs.collection("households").document(hid).get().await()
        attachHousehold(hid, house.getString("name") ?: "Ghar Ledger")
    }

    // ------------------------------------------------------------------ household

    suspend fun createHousehold(name: String): Result<Unit> = op {
        val fs = requireFirestore()
        val user = requireAuth().currentUser ?: error("Please sign in first.")
        requireOnline()
        val houseName = name.trim().ifBlank { "Ghar Ledger" }
        val ref = fs.collection("households").document()
        ref.set(mapOf("name" to houseName, "ownerUid" to user.uid, "createdAt" to FieldValue.serverTimestamp())).await()
        ref.collection("members").document(user.uid).set(
            mapOf(
                "uid" to user.uid,
                "name" to prefs.displayName.value,
                "email" to (user.email ?: ""),
                "role" to "owner",
                "joinedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        fs.collection("users").document(user.uid)
            .set(mapOf("householdId" to ref.id, "email" to (user.email ?: "")), SetOptions.merge()).await()
        attachHousehold(ref.id, houseName)
    }

    /** Creates a one-week invitation code such as "K7QM-3XRP". */
    suspend fun createInvite(): Result<String> = opValue {
        val fs = requireFirestore()
        val user = requireAuth().currentUser ?: error("Please sign in first.")
        val hid = prefs.householdId ?: error("Create a household first.")
        requireOnline()
        val code = generateCode()
        val expires = Timestamp(Date(System.currentTimeMillis() + 7L * 24 * 60 * 60 * 1000))
        fs.collection("invites").document(code).set(
            mapOf(
                "householdId" to hid,
                "createdBy" to user.uid,
                "createdAt" to FieldValue.serverTimestamp(),
                "expiresAt" to expires,
            )
        ).await()
        code.chunked(4).joinToString("-")
    }

    suspend fun joinHousehold(rawCode: String): Result<Unit> = op {
        val fs = requireFirestore()
        val user = requireAuth().currentUser ?: error("Please sign in first.")
        requireOnline()
        val code = rawCode.uppercase().filter { it.isLetterOrDigit() }
        if (code.length != 8) error("The invitation code has 8 letters/numbers, e.g. K7QM-3XRP.")
        val invite = fs.collection("invites").document(code).get().await()
        if (!invite.exists()) error("Invitation code not found. Check the code and try again.")
        val hid = invite.getString("householdId") ?: error("This invitation is not valid.")
        val expires = invite.getTimestamp("expiresAt")
        if (expires != null && expires.toDate().time < System.currentTimeMillis()) {
            error("This invitation has expired. Ask for a new code.")
        }
        fs.collection("households").document(hid).collection("members").document(user.uid).set(
            mapOf(
                "uid" to user.uid,
                "name" to prefs.displayName.value,
                "email" to (user.email ?: ""),
                "role" to "member",
                "inviteCode" to code,
                "joinedAt" to FieldValue.serverTimestamp(),
            )
        ).await()
        fs.collection("users").document(user.uid)
            .set(mapOf("householdId" to hid, "email" to (user.email ?: "")), SetOptions.merge()).await()
        val house = fs.collection("households").document(hid).get().await()
        attachHousehold(hid, house.getString("name") ?: "Ghar Ledger")
    }

    private suspend fun attachHousehold(hid: String, name: String) {
        val uid = requireAuth().currentUser?.uid ?: return
        prefs.householdId = hid
        prefs.householdName = name
        // Existing entries made on this phone before sync join the shared ledger.
        db.transactionDao().moveToHousehold(hid, uid)
        _state.update { it.copy(householdId = hid, householdName = name, error = null) }
        startListening(hid)
        pushPending()
    }

    // ------------------------------------------------------------------ sync engine

    fun syncNow() {
        val hid = prefs.householdId ?: return
        _state.update { it.copy(error = null) }
        startListening(hid)
        pushPending()
    }

    /** Uploads every transaction changed on this phone. Safe to call repeatedly (idempotent). */
    fun pushPending() {
        val fs = firestore ?: return
        val hid = prefs.householdId ?: return
        if (auth?.currentUser == null) return
        scope.launch(Dispatchers.IO) {
            val pending = db.transactionDao().getPending()
            for (tx in pending) {
                val t = if (tx.householdId == hid) tx else tx.copy(householdId = hid)
                val key = t.id + "@" + t.updatedAt
                if (!inFlight.add(key)) continue
                _state.update { it.copy(uploading = inFlight.size) }
                val task = fs.collection("households").document(hid)
                    .collection("transactions").document(t.id)
                    .set(toMap(t))
                scope.launch(Dispatchers.IO) {
                    try {
                        task.await() // completes when the server confirms (waits while offline)
                        db.transactionDao().markSynced(t.id, t.updatedAt)
                        markSyncTime()
                        _state.update { it.copy(error = null) }
                    } catch (e: Exception) {
                        _state.update { it.copy(error = friendly(e)) }
                    } finally {
                        inFlight.remove(key)
                        _state.update { it.copy(uploading = inFlight.size) }
                    }
                }
            }
        }
    }

    private fun startListening(hid: String) {
        val fs = firestore ?: return
        stopListening()
        listener = fs.collection("households").document(hid).collection("transactions")
            .addSnapshotListener(MetadataChanges.INCLUDE) { snap, err ->
                if (err != null) {
                    _state.update { it.copy(error = friendly(err)) }
                    return@addSnapshotListener
                }
                if (snap == null) return@addSnapshotListener
                val remotes = snap.documentChanges
                    .filter { it.type != DocumentChange.Type.REMOVED }
                    .map { it.document }
                    .filter { !it.metadata.hasPendingWrites() }
                    .mapNotNull { fromDoc(it, hid) }
                val fromServer = !snap.metadata.isFromCache
                scope.launch(Dispatchers.IO) {
                    mergeMutex.withLock { mergeRemote(remotes) }
                    if (fromServer) {
                        markSyncTime()
                        _state.update { it.copy(error = null) }
                    }
                }
            }
    }

    private fun stopListening() {
        listener?.remove()
        listener = null
    }

    private suspend fun mergeRemote(remotes: List<TransactionEntity>) {
        if (remotes.isEmpty()) return
        val dao = db.transactionDao()
        var needsPush = false
        for (remote in remotes) {
            val local = dao.getById(remote.id)
            when (val d = MergePolicy.resolve(local, remote)) {
                is MergePolicy.Decision.TakeRemote -> {
                    repo.ensureCategory(d.entity)
                    dao.upsert(d.entity)
                }
                MergePolicy.Decision.KeepLocal -> {
                    if (local != null && local.syncStatus != SyncStatus.PENDING) {
                        dao.upsert(local.copy(syncStatus = SyncStatus.PENDING))
                    }
                    needsPush = true
                }
                MergePolicy.Decision.Same -> {
                    if (local != null && local.syncStatus == SyncStatus.PENDING) dao.markSynced(local.id, local.updatedAt)
                }
            }
        }
        if (needsPush) pushPending()
    }

    private fun markSyncTime() {
        val now = System.currentTimeMillis()
        prefs.lastSyncAt = now
        _state.update { it.copy(lastSyncAt = now) }
    }

    // ------------------------------------------------------------------ helpers

    private fun toMap(t: TransactionEntity): Map<String, Any> = mapOf(
        "id" to t.id,
        "householdId" to t.householdId,
        "categoryId" to t.categoryId,
        "categoryName" to t.categoryName,
        "categoryIcon" to t.categoryIcon,
        "type" to t.type,
        "amountPaisa" to t.amountPaisa,
        "dateEpochDay" to t.dateEpochDay,
        "description" to t.description,
        "merchant" to t.merchant,
        "details" to t.details,
        "createdAt" to t.createdAt,
        "updatedAt" to t.updatedAt,
        "createdBy" to t.createdBy,
        "createdByName" to t.createdByName,
        "deleted" to t.deleted,
    )

    private fun fromDoc(d: DocumentSnapshot, hid: String): TransactionEntity? {
        return try {
            TransactionEntity(
                id = d.getString("id") ?: d.id,
                householdId = hid,
                categoryId = d.getString("categoryId") ?: return null,
                categoryName = d.getString("categoryName") ?: "Other Expenses",
                categoryIcon = d.getString("categoryIcon") ?: "category",
                type = d.getString("type") ?: return null,
                amountPaisa = d.getLong("amountPaisa") ?: return null,
                dateEpochDay = d.getLong("dateEpochDay") ?: return null,
                description = d.getString("description") ?: "",
                merchant = d.getString("merchant") ?: "",
                details = d.getString("details") ?: "",
                createdAt = d.getLong("createdAt") ?: 0L,
                updatedAt = d.getLong("updatedAt") ?: return null,
                createdBy = d.getString("createdBy") ?: "",
                createdByName = d.getString("createdByName") ?: "",
                deleted = d.getBoolean("deleted") ?: false,
                syncStatus = SyncStatus.SYNCED,
            )
        } catch (e: Exception) {
            null
        }
    }

    private fun generateCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789" // no 0/O/1/I confusion
        val rnd = SecureRandom()
        return (1..8).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
    }

    private fun requireAuth(): FirebaseAuth = auth ?: error("Cloud sync is not set up yet.")
    private fun requireFirestore(): FirebaseFirestore = firestore ?: error("Cloud sync is not set up yet.")
    private fun requireOnline() {
        if (!_state.value.online) error("No internet connection. Please connect and try again.")
    }

    private suspend fun op(block: suspend () -> Unit): Result<Unit> = opValue(block)

    private suspend fun <T> opValue(block: suspend () -> T): Result<T> {
        _state.update { it.copy(busy = true) }
        return try {
            Result.success(block())
        } catch (e: Exception) {
            Result.failure(Exception(friendly(e), e))
        } finally {
            _state.update { it.copy(busy = false) }
        }
    }

    private fun friendly(e: Throwable): String = when (e) {
        is FirebaseAuthWeakPasswordException -> "Password is too weak. Use at least 6 characters."
        is FirebaseAuthUserCollisionException -> "An account with this email already exists. Please sign in instead."
        is FirebaseAuthInvalidUserException -> "No account found with this email."
        is FirebaseAuthInvalidCredentialsException -> "Email or password is incorrect."
        is FirebaseNetworkException -> "No internet connection. Please try again."
        is FirebaseFirestoreException -> when (e.code) {
            FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                "Permission denied. Make sure the Firestore security rules from the setup guide are published."
            FirebaseFirestoreException.Code.UNAVAILABLE -> "Cloud is unreachable right now. Changes are saved and will sync later."
            else -> "Cloud error: ${e.message}"
        }
        else -> {
            val msg = e.message ?: "Something went wrong."
            if (msg.contains("CONFIGURATION_NOT_FOUND") || msg.contains("OPERATION_NOT_ALLOWED")) {
                "Email/Password sign-in is not enabled in Firebase. See the setup guide, step 3."
            } else msg
        }
    }

    private fun registerConnectivity() {
        try {
            val cm = app.getSystemService(ConnectivityManager::class.java) ?: return
            val net = cm.activeNetwork
            val online = net != null &&
                cm.getNetworkCapabilities(net)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true
            _state.update { it.copy(online = online) }
            cm.registerDefaultNetworkCallback(object : ConnectivityManager.NetworkCallback() {
                override fun onAvailable(network: Network) {
                    _state.update { it.copy(online = true) }
                    pushPending()
                }

                override fun onLost(network: Network) {
                    _state.update { it.copy(online = false) }
                }
            })
        } catch (e: Exception) {
            // Connectivity monitoring is best-effort only.
        }
    }
}
