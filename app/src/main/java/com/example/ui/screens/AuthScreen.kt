package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.AppRegistration
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Business
import androidx.compose.material.icons.rounded.DashboardCustomize
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Login
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.QrCodeScanner
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material.icons.rounded.WorkOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.attemptAutoSignIn
import com.example.auth.onGoogleSignInClicked
import com.example.data.PendingRegistration
import com.example.ui.components.InlineErrorBanner

private enum class AuthMode {
    SIGN_IN, REGISTER
}

private enum class PillarTone {
    PRIMARY, SECONDARY, TERTIARY
}

@Composable
fun AuthScreen(
    allowAutoSignIn: Boolean = true,
    onAuthSuccess: (PendingRegistration?) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var authMode by rememberSaveable { mutableStateOf(AuthMode.SIGN_IN) }
    var organizationName by rememberSaveable { mutableStateOf("") }
    var jobTitle by rememberSaveable { mutableStateOf("") }
    var displayName by rememberSaveable { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = authMode == AuthMode.REGISTER) {
        authMode = AuthMode.SIGN_IN
        errorMessage = null
    }

    LaunchedEffect(allowAutoSignIn) {
        if (allowAutoSignIn) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { onAuthSuccess(null) },
                onUnauthenticated = { /* Ready for interactive sign-in or registration */ },
                scope = scope
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                // Unified Business ERP Brand Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(42.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.DashboardCustomize,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(22.dp)
                                )
                            }
                        }
                        Column {
                            Text(
                                text = "Business ERP & AI",
                                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "GST • BILLING • CRM • HRMS",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "INR ₹ • AI",
                                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Editorial Business ERP Hero Showcase Card
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(196.dp)
                        .clip(MaterialTheme.shapes.extraLarge)
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_erp_suite_hero_1796445664753),
                        contentDescription = stringResource(R.string.cd_hero_workspace),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    // Layered left-to-right + bottom atmospheric scrim so artwork shines on the right
                    // while overlay typography on the left stays high-contrast
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        Color(0xD9072A2B),
                                        Color(0x99072A2B),
                                        Color.Transparent
                                    )
                                )
                            )
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(
                                Brush.verticalGradient(
                                    colors = listOf(
                                        Color.Transparent,
                                        Color(0xB8062022)
                                    )
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomStart)
                            .fillMaxWidth(0.84f)
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.secondary
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondary,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (authMode == AuthMode.SIGN_IN) "ALL-IN-ONE ERP SUITE" else "NEW BUSINESS WORKSPACE",
                                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSecondary
                                )
                            }
                        }
                        Text(
                            text = stringResource(R.string.auth_welcome_title),
                            style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = "Accounting • UPI & Bank AI • Invoicing • Stock • CRM • HR",
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Spacer(Modifier.height(18.dp))

                // Mode Switcher: Sign In vs Create Workspace
                SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                    SegmentedButton(
                        selected = authMode == AuthMode.SIGN_IN,
                        onClick = {
                            authMode = AuthMode.SIGN_IN
                            errorMessage = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                        modifier = Modifier.testTag("auth_tab_sign_in")
                    ) {
                        Text(stringResource(R.string.auth_tab_sign_in))
                    }
                    SegmentedButton(
                        selected = authMode == AuthMode.REGISTER,
                        onClick = {
                            authMode = AuthMode.REGISTER
                            errorMessage = null
                        },
                        shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                        modifier = Modifier.testTag("auth_tab_register")
                    ) {
                        Text(stringResource(R.string.auth_tab_register))
                    }
                }

                Spacer(Modifier.height(18.dp))

                AnimatedContent(
                    targetState = authMode,
                    transitionSpec = { fadeIn(tween(200)) togetherWith fadeOut(tween(150)) },
                    label = "auth_mode_transition"
                ) { mode ->
                    if (mode == AuthMode.SIGN_IN) {
                        SignInPanel()
                    } else {
                        RegisterPanel(
                            organizationName = organizationName,
                            onOrganizationChange = { organizationName = it; errorMessage = null },
                            jobTitle = jobTitle,
                            onJobTitleChange = { jobTitle = it; errorMessage = null },
                            displayName = displayName,
                            onDisplayNameChange = { displayName = it; errorMessage = null }
                        )
                    }
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 20.dp)
            ) {
                errorMessage?.let { msg ->
                    InlineErrorBanner(message = msg)
                    Spacer(Modifier.height(14.dp))
                }

                Button(
                    onClick = {
                        errorMessage = null
                        val registrationPayload = if (authMode == AuthMode.REGISTER) {
                            val cleanOrg = organizationName.trim()
                            val cleanTitle = jobTitle.trim()
                            val cleanName = displayName.trim()
                            when {
                                cleanOrg.length !in 1..80 -> {
                                    errorMessage = "Enter your company or business name (1–80 characters)."
                                    return@Button
                                }
                                cleanTitle.length !in 1..80 -> {
                                    errorMessage = "Enter your role or designation (1–80 characters)."
                                    return@Button
                                }
                                cleanName.length > 80 -> {
                                    errorMessage = "Display name must be at most 80 characters."
                                    return@Button
                                }
                                else -> PendingRegistration(
                                    organizationName = cleanOrg,
                                    jobTitle = cleanTitle,
                                    displayName = cleanName
                                )
                            }
                        } else {
                            null
                        }

                        isLoading = true
                        onGoogleSignInClicked(
                            context = context,
                            credentialManager = credentialManager,
                            onAuthSuccess = {
                                isLoading = false
                                onAuthSuccess(registrationPayload)
                            },
                            onAuthError = { msg ->
                                isLoading = false
                                errorMessage = msg
                            },
                            scope = scope,
                            onAuthCancelled = {
                                isLoading = false
                            }
                        )
                    },
                    enabled = !isLoading,
                    shape = MaterialTheme.shapes.medium,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(56.dp)
                        .testTag(
                            if (authMode == AuthMode.SIGN_IN) "google_sign_in_button"
                            else "google_register_button"
                        )
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.5.dp
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = stringResource(R.string.auth_signing_in),
                            style = MaterialTheme.typography.titleSmall
                        )
                    } else {
                        Icon(
                            imageVector = if (authMode == AuthMode.SIGN_IN) Icons.Rounded.Login else Icons.Rounded.AppRegistration,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = if (authMode == AuthMode.SIGN_IN) {
                                stringResource(R.string.auth_sign_in_google)
                            } else {
                                stringResource(R.string.auth_register_google)
                            },
                            style = MaterialTheme.typography.titleSmall
                        )
                    }
                }

                Spacer(Modifier.height(6.dp))

                TextButton(
                    onClick = {
                        authMode = if (authMode == AuthMode.SIGN_IN) AuthMode.REGISTER else AuthMode.SIGN_IN
                        errorMessage = null
                    },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("switch_auth_mode_button")
                ) {
                    Text(
                        text = if (authMode == AuthMode.SIGN_IN) {
                            "New here? Create a business workspace"
                        } else {
                            "Already have a workspace? Sign in with Google"
                        },
                        style = MaterialTheme.typography.labelLarge
                    )
                }

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Center,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.VerifiedUser,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text(
                        text = "Cloud-synced & secured by Google Identity",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun SignInPanel() {
    Column {
        Text(
            text = "One command center for your entire business.",
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onBackground
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = stringResource(R.string.auth_welcome_subtitle),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(Modifier.height(16.dp))

        // 6-Module Full ERP Showcase Grid (3 rows x 2 columns)
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillarChip(
                icon = Icons.Rounded.AccountBalance,
                label = stringResource(R.string.auth_pillar_accounting),
                subtitle = "GST auto-import & Day Book",
                tone = PillarTone.PRIMARY,
                modifier = Modifier.weight(1f)
            )
            PillarChip(
                icon = Icons.Rounded.QrCode2,
                label = stringResource(R.string.auth_pillar_ai_recon),
                subtitle = "Self-learning bank mapper",
                tone = PillarTone.SECONDARY,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillarChip(
                icon = Icons.Rounded.ReceiptLong,
                label = stringResource(R.string.auth_pillar_commerce),
                subtitle = "Tax invoices & quotations",
                tone = PillarTone.TERTIARY,
                modifier = Modifier.weight(1f)
            )
            PillarChip(
                icon = Icons.Rounded.QrCodeScanner,
                label = stringResource(R.string.auth_pillar_inventory),
                subtitle = "SKUs, godowns & scanner",
                tone = PillarTone.PRIMARY,
                modifier = Modifier.weight(1f)
            )
        }
        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            PillarChip(
                icon = Icons.Rounded.Mic,
                label = stringResource(R.string.auth_pillar_crm),
                subtitle = "Leads, deals & voice orders",
                tone = PillarTone.SECONDARY,
                modifier = Modifier.weight(1f)
            )
            PillarChip(
                icon = Icons.Rounded.Groups,
                label = stringResource(R.string.auth_pillar_workforce),
                subtitle = "Staff, shifts & ₹ payroll",
                tone = PillarTone.TERTIARY,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun RegisterPanel(
    organizationName: String,
    onOrganizationChange: (String) -> Unit,
    jobTitle: String,
    onJobTitleChange: (String) -> Unit,
    displayName: String,
    onDisplayNameChange: (String) -> Unit
) {
    Card(
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column {
                Text(
                    text = "Set up your Business ERP workspace",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = "Enter your business details and link your Google account to cloud-sync accounting, billing, inventory, CRM, and HR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            OutlinedTextField(
                value = organizationName,
                onValueChange = onOrganizationChange,
                label = { Text("Company / Business Name *") },
                placeholder = { Text("e.g. Bharat Traders Pvt. Ltd.") },
                leadingIcon = { Icon(Icons.Rounded.Business, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_org_input")
            )

            OutlinedTextField(
                value = jobTitle,
                onValueChange = onJobTitleChange,
                label = { Text("Your Role / Designation *") },
                placeholder = { Text("e.g. Director / Chief Accountant") },
                leadingIcon = { Icon(Icons.Rounded.WorkOutline, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_job_title_input")
            )

            OutlinedTextField(
                value = displayName,
                onValueChange = onDisplayNameChange,
                label = { Text("Preferred Display Name (optional)") },
                placeholder = { Text("Defaults to your Google account name") },
                leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("register_display_name_input")
            )
        }
    }
}

@Composable
fun CompleteRegistrationScreen(
    userDisplayName: String,
    userEmail: String,
    isSubmitting: Boolean,
    onCompleteRegistration: (displayName: String, organizationName: String, jobTitle: String) -> Unit,
    onSignOut: () -> Unit
) {
    var displayName by rememberSaveable(userDisplayName) { mutableStateOf(userDisplayName) }
    var organizationName by rememberSaveable { mutableStateOf("") }
    var jobTitle by rememberSaveable { mutableStateOf("") }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer
                ) {
                    Text(
                        text = "SIGNED IN AS $userEmail",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }

                Text(
                    text = stringResource(R.string.auth_complete_setup_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )

                Text(
                    text = "Add your company profile to initialize your private Business ERP, GST accounting, billing, CRM, and workforce workspace.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Card(
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        OutlinedTextField(
                            value = organizationName,
                            onValueChange = { organizationName = it; errorMessage = null },
                            label = { Text("Company / Business Name *") },
                            placeholder = { Text("e.g. Bharat Traders Pvt. Ltd.") },
                            leadingIcon = { Icon(Icons.Rounded.Business, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_org_input")
                        )
                        OutlinedTextField(
                            value = jobTitle,
                            onValueChange = { jobTitle = it; errorMessage = null },
                            label = { Text("Your Role / Designation *") },
                            placeholder = { Text("e.g. Owner / Finance Head") },
                            leadingIcon = { Icon(Icons.Rounded.WorkOutline, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_job_title_input")
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it; errorMessage = null },
                            label = { Text("Display Name *") },
                            leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("setup_display_name_input")
                        )
                    }
                }

                errorMessage?.let { msg ->
                    InlineErrorBanner(message = msg)
                }
            }

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        val cleanOrg = organizationName.trim()
                        val cleanTitle = jobTitle.trim()
                        val cleanName = displayName.trim()
                        when {
                            cleanOrg.length !in 1..80 -> errorMessage = "Company name must be 1 to 80 characters."
                            cleanTitle.length !in 1..80 -> errorMessage = "Role or designation must be 1 to 80 characters."
                            cleanName.length !in 1..80 -> errorMessage = "Display name must be 1 to 80 characters."
                            else -> onCompleteRegistration(cleanName, cleanOrg, cleanTitle)
                        }
                    },
                    enabled = !isSubmitting,
                    shape = MaterialTheme.shapes.medium,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("complete_registration_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(10.dp))
                        Text("Creating Workspace…")
                    } else {
                        Text(stringResource(R.string.auth_complete_setup_cta))
                    }
                }

                OutlinedButton(
                    onClick = onSignOut,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("setup_sign_out_button")
                ) {
                    Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Switch Google Account")
                }
            }
        }
    }
}

@Composable
private fun PillarChip(
    icon: ImageVector,
    label: String,
    subtitle: String,
    tone: PillarTone,
    modifier: Modifier = Modifier
) {
    val iconContainer = when (tone) {
        PillarTone.PRIMARY -> MaterialTheme.colorScheme.primaryContainer
        PillarTone.SECONDARY -> MaterialTheme.colorScheme.secondaryContainer
        PillarTone.TERTIARY -> MaterialTheme.colorScheme.tertiaryContainer
    }
    val iconTint = when (tone) {
        PillarTone.PRIMARY -> MaterialTheme.colorScheme.primary
        PillarTone.SECONDARY -> MaterialTheme.colorScheme.secondary
        PillarTone.TERTIARY -> MaterialTheme.colorScheme.tertiary
    }

    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.medium,
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
        ),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = iconContainer,
                modifier = Modifier.size(34.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
