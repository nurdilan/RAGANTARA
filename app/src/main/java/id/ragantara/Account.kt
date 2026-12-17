package id.ragantara

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@Composable
fun Account() {
    val ctx = LocalContext.current
    val cloud = remember { Cloud(ctx) }
    val scope = rememberCoroutineScope()
    var signedIn by remember { mutableStateOf(cloud.signedIn) }
    var email by remember { mutableStateOf("") }
    var password by remember { mutableStateOf("") }
    var message by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val done = stringResource(R.string.done)
    val confirm = stringResource(R.string.check_email)
    fun run(block: () -> String) {
        busy = true
        scope.launch {
            message = withContext(Dispatchers.IO) { runCatching(block).getOrElse { it.message ?: "Error" } }
            signedIn = cloud.signedIn
            busy = false
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        if (signedIn) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton({ run { cloud.upload(Store.saved(ctx.filesDir).toList()); done } }, enabled = !busy) {
                    Text(stringResource(R.string.upload))
                }
                TextButton({ cloud.signOut(Store.saved(ctx.filesDir).toList()); signedIn = false }, enabled = !busy) { Text(stringResource(R.string.sign_out)) }
            }
        } else {
            OutlinedTextField(email, { email = it }, Modifier.fillMaxWidth(), label = { Text("Email") }, singleLine = true)
            OutlinedTextField(password, { password = it }, Modifier.fillMaxWidth(), label = { Text(stringResource(R.string.password)) },
                singleLine = true, visualTransformation = PasswordVisualTransformation())
            Row {
                TextButton({ run { cloud.signIn(email.trim(), password); "" } }, enabled = !busy) { Text(stringResource(R.string.sign_in)) }
                TextButton({ run { if (cloud.signUp(email.trim(), password)) "" else confirm } }, enabled = !busy) { Text(stringResource(R.string.sign_up)) }
            }
        }
        if (message.isNotEmpty()) Text(message)
    }
}
