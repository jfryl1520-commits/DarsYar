package ir.darsyar.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ir.darsyar.R
import ir.darsyar.domain.Profile

@Composable
fun Registration() {
    val returning = library.current.books.isNotEmpty()
    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Art(R.drawable.logo, 45)
            Spacer(Modifier.width(6.dp))
            Text("درس‌یار", color = Ink, fontSize = 27.sp, fontWeight = FontWeight.Bold)
        }
        Spacer(Modifier.height(18.dp))
        Column(
            Modifier.widthIn(max = 440.dp)
                .fillMaxWidth()
                .shadow(7.dp, RoundedCornerShape(28.dp), spotColor = Color(0xff529ab8))
                .background(Color.White)
        ) {
            Column(
                Modifier.fillMaxWidth()
                    .background(
                        Brush.verticalGradient(listOf(Color(0xffd5f6ff), Color(0xff98ddff)))
                    )
                    .padding(top = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    if (returning) "خوش برگشتی!" else "به درس‌یار خوش اومدی!",
                    fontSize = 22.sp,
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                    textAlign = TextAlign.Center,
                )
                Image(
                    painterResource(R.drawable.owl),
                    contentDescription = "جغد راهنما",
                    modifier = Modifier.padding(top = 8.dp).fillMaxWidth().height(135.dp),
                )
            }
            Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Title("ثبت‌نام در درس‌یار", R.drawable.pencil, 19)
                Hint(
                    if (returning) "کتاب‌ها و نوت‌های قبلی‌ات همین‌جا می‌مانند."
                    else "اسمت رو بنویس تا با هم شروع کنیم."
                )
                ProfileForm()
                Text(
                    "نام و نام خانوادگی فقط روی همین گوشی ذخیره می‌شوند.",
                    Modifier.fillMaxWidth(),
                    textAlign = TextAlign.Center,
                    fontSize = 12.sp,
                    color = Muted,
                    lineHeight = 20.sp,
                )
            }
        }
    }
}

@Composable
fun ProfileCard(profile: Profile) {
    var editing by rememberSaveable(profile.firstName, profile.lastName) { mutableStateOf(false) }
    Panel {
        Title("پروفایل من", R.drawable.star, 18)
        if (editing) {
            ProfileForm(profile) { editing = false }
        } else {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Tile(R.drawable.logo, Mint)
                Text(
                    profile.fullName,
                    Modifier.weight(1f),
                    color = Ink,
                    fontWeight = FontWeight.Bold,
                )
                Action("ویرایش نام", id = R.drawable.pencil) { editing = true }
            }
        }
    }
}

@Composable
private fun ProfileForm(profile: Profile? = null, close: () -> Unit = {}) {
    val vm = model.current
    val saving by vm.savingProfile.collectAsState()
    val focus = LocalFocusManager.current
    val firstFocus = remember { FocusRequester() }
    val lastFocus = remember { FocusRequester() }
    var first by rememberSaveable { mutableStateOf(profile?.firstName.orEmpty()) }
    var last by rememberSaveable { mutableStateOf(profile?.lastName.orEmpty()) }
    var submitted by rememberSaveable { mutableStateOf(false) }

    fun submit() {
        if (saving) return
        submitted = true
        val result = Profile.from(first, last)
        if (result == null) {
            if (!Profile.valid(first)) firstFocus.requestFocus() else lastFocus.requestFocus()
            return
        }
        focus.clearFocus()
        if (result == profile) close() else vm.saveProfile(result)
    }

    NameField(
        "نام",
        first,
        "firstName",
        firstFocus,
        submitted,
        saving,
        ImeAction.Next,
        { first = it },
        { lastFocus.requestFocus() },
    )
    NameField(
        "نام خانوادگی",
        last,
        "lastName",
        lastFocus,
        submitted,
        saving,
        ImeAction.Done,
        { last = it },
        { submit() },
    )
    Spacer(Modifier.height(1.dp))
    if (saving) {
        LinearProgressIndicator(Modifier.fillMaxWidth())
    } else {
        Action(
            if (profile == null) "ثبت‌نام و شروع" else "ذخیرهٔ تغییرات",
            primary = true,
            id = if (profile == null) R.drawable.rocket else R.drawable.done,
            mod = Modifier.fillMaxWidth(),
        ) {
            submit()
        }
        if (profile != null) Action("انصراف", mod = Modifier.fillMaxWidth(), onClick = close)
    }
}

@Composable
private fun NameField(
    label: String,
    value: String,
    tag: String,
    focus: FocusRequester,
    submitted: Boolean,
    saving: Boolean,
    action: ImeAction,
    change: (String) -> Unit,
    next: () -> Unit,
) {
    val error =
        when {
            !submitted || Profile.valid(value) -> null
            value.isBlank() -> "$label را وارد کن."
            Profile.normalize(value).length > 64 -> "$label باید حداکثر ۶۴ حرف باشد."
            else -> "$label را با حروف بنویس."
        }
    OutlinedTextField(
        value = value,
        onValueChange = change,
        modifier = Modifier.fillMaxWidth().focusRequester(focus).testTag(tag),
        singleLine = true,
        readOnly = saving,
        label = { Text(label, fontFamily = font) },
        textStyle =
            LocalTextStyle.current.copy(
                fontFamily = font,
                textDirection = TextDirection.ContentOrRtl,
            ),
        trailingIcon =
            if (Profile.valid(value)) {
                { Art(R.drawable.done, 23) }
            } else null,
        isError = error != null,
        supportingText =
            if (error != null) {
                { Text(error, fontFamily = font, color = Danger) }
            } else null,
        shape = RoundedCornerShape(16.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color(0xfff8fcff),
                unfocusedBorderColor = Color(0xffbfdfef),
                focusedContainerColor = Color.White,
            ),
        keyboardOptions = KeyboardOptions(imeAction = action),
        keyboardActions = KeyboardActions(onNext = { next() }, onDone = { next() }),
    )
}
