package com.yourteam.nextstop.ui.auth

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.GpsFixed
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Route
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.yourteam.nextstop.R
import com.yourteam.nextstop.ui.components.CustomPlacesSearchField

private enum class AuthPortal {
    STUDENT,
    DRIVER
}

@Composable
fun LoginScreen(
    authViewModel: AuthViewModel
) {
    val context = LocalContext.current
    val authState by authViewModel.authState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }

    val unauthState = authState as? AuthState.Unauthenticated ?: AuthState.Unauthenticated()

    var selectedPortal by remember { mutableStateOf(AuthPortal.STUDENT) }
    // Separate Log In (0) / Sign Up (1) state per portal
    var studentAuthTab by remember { mutableIntStateOf(0) }
    var driverAuthTab by remember { mutableIntStateOf(0) }

    // Student Sign Up form fields
    var studentFullName by remember { mutableStateOf("") }
    var studentBoardingStop by remember { mutableStateOf("") }

    // Driver Sign Up form fields
    var driverFullName by remember { mutableStateOf("") }
    var driverVehicleNote by remember { mutableStateOf("") }

    LaunchedEffect(unauthState.errorMessage) {
        val err = unauthState.errorMessage
        if (!err.isNullOrBlank()) {
            snackbarHostState.showSnackbar(err)
            authViewModel.clearError()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                modifier = Modifier.size(72.dp)
            ) {
                Image(
                    painter = painterResource(id = R.drawable.ic_bus_marker),
                    contentDescription = "NextStop Karachi Logo",
                    modifier = Modifier.padding(14.dp)
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "NextStop Karachi",
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Choose Student / Passenger or Bus Driver Portal",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )

            Spacer(modifier = Modifier.height(16.dp))

            // Top Portal Selector: Student vs Driver
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("auth_portal_selector"),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                PortalSelectorCard(
                    title = "Student / Passenger",
                    subtitle = "Track buses & ETAs",
                    icon = Icons.Default.Person,
                    selected = selectedPortal == AuthPortal.STUDENT,
                    onClick = { selectedPortal = AuthPortal.STUDENT },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("portal_student_button")
                )
                PortalSelectorCard(
                    title = "Bus Driver",
                    subtitle = "Broadcast live GPS",
                    icon = Icons.Default.DirectionsBus,
                    selected = selectedPortal == AuthPortal.DRIVER,
                    onClick = { selectedPortal = AuthPortal.DRIVER },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("portal_driver_button")
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            if (selectedPortal == AuthPortal.STUDENT) {
                StudentAuthPortalCard(
                    selectedTab = studentAuthTab,
                    onTabSelected = { studentAuthTab = it },
                    fullName = studentFullName,
                    onFullNameChange = { studentFullName = it },
                    boardingStop = studentBoardingStop,
                    onBoardingStopChange = { studentBoardingStop = it },
                    isSubmitting = unauthState.isSubmitting,
                    onLoginClick = {
                        authViewModel.signInWithGoogle(
                            activityContext = context,
                            requestedRole = "student"
                        )
                    },
                    onSignUpClick = {
                        authViewModel.signInWithGoogle(
                            activityContext = context,
                            requestedRole = "student",
                            preferredName = studentFullName,
                            preferredHomeStop = studentBoardingStop
                        )
                    }
                )
            } else {
                DriverAuthPortalCard(
                    selectedTab = driverAuthTab,
                    onTabSelected = { driverAuthTab = it },
                    driverName = driverFullName,
                    onDriverNameChange = { driverFullName = it },
                    vehicleNote = driverVehicleNote,
                    onVehicleNoteChange = { driverVehicleNote = it },
                    isSubmitting = unauthState.isSubmitting,
                    onLoginClick = {
                        authViewModel.signInWithGoogle(
                            activityContext = context,
                            requestedRole = "driver"
                        )
                    },
                    onSignUpClick = {
                        val combinedName = driverFullName.trim().let { name ->
                            val busTag = driverVehicleNote.trim()
                            when {
                                name.isNotBlank() && busTag.isNotBlank() -> "$name ($busTag)"
                                name.isNotBlank() -> name
                                else -> null
                            }
                        }
                        authViewModel.signInWithGoogle(
                            activityContext = context,
                            requestedRole = "driver",
                            preferredName = combinedName
                        )
                    }
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            OutlinedButton(
                onClick = {
                    authViewModel.signInWithGoogle(
                        activityContext = context,
                        requestedRole = "admin"
                    )
                },
                enabled = !unauthState.isSubmitting,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.testTag("admin_login_button")
            ) {
                Icon(
                    imageVector = Icons.Default.AdminPanelSettings,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Fleet Admin Login")
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Testing both roles? Sign out from the top bar anytime to switch between Student and Driver.",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(horizontal = 8.dp)
            )
        }
    }
}

@Composable
private fun PortalSelectorCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val containerColor = if (selected) {
        MaterialTheme.colorScheme.primaryContainer
    } else {
        MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
    }
    val border = if (selected) {
        BorderStroke(2.dp, MaterialTheme.colorScheme.primary)
    } else {
        BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    }

    Card(
        onClick = onClick,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = containerColor),
        border = border,
        modifier = modifier
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = icon,
                contentDescription = title,
                tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(26.dp)
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
        }
    }
}

@Composable
private fun StudentAuthPortalCard(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    boardingStop: String,
    onBoardingStopChange: (String) -> Unit,
    isSubmitting: Boolean,
    onLoginClick: () -> Unit,
    onSignUpClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.Person,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Student & Passenger Portal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { onTabSelected(0) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("student_tab_login")
                ) {
                    Text("Student Log In")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { onTabSelected(1) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("student_tab_signup")
                ) {
                    Text("Student Sign Up")
                }
            }

            if (selectedTab == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Route,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Track Sindh Peoples Bus Route R9, EV & Pink Bus live on OpenFreeMap with real-time ETAs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onLoginClick,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("student_login_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Log In as Student", fontWeight = FontWeight.SemiBold)
                    }
                }

                TextButton(
                    onClick = { onTabSelected(1) },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("switch_student_signup")
                ) {
                    Text("New passenger? Create a Student Account")
                }
            } else {
                OutlinedTextField(
                    value = fullName,
                    onValueChange = onFullNameChange,
                    label = { Text("Student / Passenger Name (optional)") },
                    placeholder = { Text("e.g., Ayesha Khan") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("student_signup_name_input")
                )

                CustomPlacesSearchField(
                    label = "Preferred Boarding Stop (optional)",
                    initialValue = boardingStop,
                    onPlaceSelected = { name, _, _ -> onBoardingStopChange(name) }
                )

                Button(
                    onClick = onSignUpClick,
                    enabled = !isSubmitting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("student_signup_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Default.AccountCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Up as Student", fontWeight = FontWeight.SemiBold)
                    }
                }

                TextButton(
                    onClick = { onTabSelected(0) },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("switch_student_login")
                ) {
                    Text("Already have a Student account? Log In")
                }
            }
        }
    }
}

@Composable
private fun DriverAuthPortalCard(
    selectedTab: Int,
    onTabSelected: (Int) -> Unit,
    driverName: String,
    onDriverNameChange: (String) -> Unit,
    vehicleNote: String,
    onVehicleNoteChange: (String) -> Unit,
    isSubmitting: Boolean,
    onLoginClick: () -> Unit,
    onSignUpClick: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.45f)
        )
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Default.DirectionsBus,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.tertiary
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Driver Console Portal",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
            }

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                SegmentedButton(
                    selected = selectedTab == 0,
                    onClick = { onTabSelected(0) },
                    shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                    modifier = Modifier.testTag("driver_tab_login")
                ) {
                    Text("Driver Log In")
                }
                SegmentedButton(
                    selected = selectedTab == 1,
                    onClick = { onTabSelected(1) },
                    shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                    modifier = Modifier.testTag("driver_tab_signup")
                ) {
                    Text("Driver Sign Up")
                }
            }

            if (selectedTab == 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.GpsFixed,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Text(
                            text = "Start trips on Route R9 & Karachi routes to broadcast real device GPS coordinates to passengers.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onLoginClick,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("driver_login_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onTertiary
                        )
                    } else {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Log In as Driver", fontWeight = FontWeight.SemiBold)
                    }
                }

                TextButton(
                    onClick = { onTabSelected(1) },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("switch_driver_signup")
                ) {
                    Text("New driver? Create a Driver Account")
                }
            } else {
                OutlinedTextField(
                    value = driverName,
                    onValueChange = onDriverNameChange,
                    label = { Text("Driver Full Name (optional)") },
                    placeholder = { Text("e.g., Tariq Mahmood") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driver_signup_name_input")
                )

                OutlinedTextField(
                    value = vehicleNote,
                    onValueChange = onVehicleNoteChange,
                    label = { Text("Bus / Vehicle Plate (optional)") },
                    placeholder = { Text("e.g., KHI-R9-001") },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("driver_signup_vehicle_input")
                )

                Text(
                    text = "New driver accounts can select Route R9 and Karachi fleet routes immediately for live GPS broadcasting.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = onSignUpClick,
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.tertiary,
                        contentColor = MaterialTheme.colorScheme.onTertiary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("driver_signup_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(22.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onTertiary
                        )
                    } else {
                        Icon(Icons.Default.DirectionsBus, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Sign Up as Driver", fontWeight = FontWeight.SemiBold)
                    }
                }

                TextButton(
                    onClick = { onTabSelected(0) },
                    modifier = Modifier
                        .align(Alignment.CenterHorizontally)
                        .testTag("switch_driver_login")
                ) {
                    Text("Already have a Driver account? Log In")
                }
            }
        }
    }
}
