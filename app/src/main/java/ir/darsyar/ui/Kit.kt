package ir.darsyar.ui

import androidx.compose.animation.*
import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.*
import androidx.compose.ui.text.font.*
import androidx.compose.ui.text.style.*
import androidx.compose.ui.unit.*
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import ir.darsyar.*
import ir.darsyar.R
import ir.darsyar.State
import ir.darsyar.data.*
import ir.darsyar.domain.*
import kotlinx.coroutines.*

val Ink = Color(0xff193e60)
val Muted = Color(0xff496a85)
val Teal = Color(0xff008776)
val Sky = Color(0xffe1f4ff)
val Mint = Color(0xffdaf9ee)
val Sun = Color(0xfffff1cb)
val Peach = Color(0xffffe6df)
val Danger = Color(0xffb64835)
val paper = listOf(Sky, Sun, Mint, Peach, Color(0xffe8f7cf), Color(0xffdef7ff))
val covers =
    listOf(
            0xff4a9fec,
            0xff29bbca,
            0xff0dbb95,
            0xff69b963,
            0xff488ccc,
            0xfffe8164,
            0xfff3a342,
            0xffdf9155,
            0xff27b5aa,
            0xffffbf49,
            0xff21ac7f,
            0xff60ade0,
            0xff318ebb,
        )
        .map { Color(it) }
val artIds =
    listOf(
        R.drawable.lesson0,
        R.drawable.lesson1,
        R.drawable.lesson2,
        R.drawable.lesson3,
        R.drawable.lesson4,
        R.drawable.lesson5,
        R.drawable.lesson6,
        R.drawable.lesson7,
        R.drawable.lesson8,
        R.drawable.lesson9,
        R.drawable.lesson10,
        R.drawable.lesson11,
        R.drawable.lesson12,
        R.drawable.books,
    )
val font = FontFamily(Font(R.font.vazir), Font(R.font.vazir_bold, FontWeight.Bold))
val model = staticCompositionLocalOf<StudyVM> { error("StudyVM") }
val library = compositionLocalOf { State() }
val clock = compositionLocalOf { System.currentTimeMillis() }
val go = staticCompositionLocalOf<(String) -> Unit> { error("nav") }

@Composable
fun Art(id: Int, size: Int = 36, mod: Modifier = Modifier) {
    Image(painterResource(id), null, mod.size(size.dp))
}

@Composable
fun Tile(id: Int, bg: Color = Sky, size: Int = 44) {
    Box(
        Modifier.size(size.dp).background(bg, RoundedCornerShape((size / 3).dp)),
        contentAlignment = Alignment.Center,
    ) {
        Art(id, size * 4 / 5)
    }
}

@Composable
fun Title(s: String, id: Int = 0, size: Int = 21) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (id != 0) Art(id, 34)
        Text(
            s,
            fontWeight = FontWeight.Bold,
            fontSize = size.sp,
            color = Ink,
            lineHeight = (size + 10).sp,
        )
    }
}

@Composable
fun Hint(s: String, c: Color = Muted) {
    Text(s, fontSize = 13.sp, lineHeight = 22.sp, color = c)
}

@Composable
fun Panel(
    mod: Modifier = Modifier,
    bg: Color = Color.White,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = RoundedCornerShape(22.dp)
    Column(
        mod.fillMaxWidth()
            .padding(bottom = 4.dp)
            .shadow(4.dp, shape, ambientColor = Ink, spotColor = Color(0xff72bad4))
            .background(bg, shape)
            .border(1.dp, Color.White.copy(.8f), shape)
            .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        content = content,
    )
}

@Composable
fun Action(
    label: String,
    primary: Boolean = false,
    id: Int = 0,
    mod: Modifier = Modifier,
    danger: Boolean = false,
    onClick: () -> Unit,
) {
    val shape = RoundedCornerShape(15.dp)
    val color = if (danger) Peach else if (primary) Color(0xff08ae99) else Sky
    Row(
        mod.padding(bottom = 3.dp)
            .drawBehind {
                drawRoundRect(
                    if (danger) Color(0xffffcfc4) else if (primary) Teal else Color(0xffc7e5f4),
                    topLeft = androidx.compose.ui.geometry.Offset(0f, 3.dp.toPx()),
                    cornerRadius = androidx.compose.ui.geometry.CornerRadius(15.dp.toPx()),
                )
            }
            .clip(shape)
            .background(color)
            .clickable(onClick = onClick)
            .heightIn(min = 44.dp)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
    ) {
        if (id != 0) Art(id, 24)
        Text(
            label,
            color = if (danger) Danger else if (primary) Color.White else Ink,
            fontWeight = FontWeight.Bold,
            fontSize = 14.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun Rail(content: @Composable RowScope.() -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(vertical = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(7.dp),
        verticalAlignment = Alignment.CenterVertically,
        content = content,
    )
}

@Composable
fun Bar(value: Float) {
    Box(
        Modifier.fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(10.dp))
            .background(Color(0xffc9e6f4))
    ) {
        Box(
            Modifier.fillMaxWidth(value.coerceIn(0f, 1f))
                .fillMaxHeight()
                .background(
                    Brush.verticalGradient(listOf(Color(0xff47dfbc), Color(0xff00af99))),
                    RoundedCornerShape(10.dp),
                )
        )
    }
}

@Composable
fun Field(
    title: String,
    value: String,
    multi: Boolean = false,
    number: Boolean = false,
    change: (String) -> Unit,
) {
    OutlinedTextField(
        value,
        {
            if (!number) change(it)
            else if (it.length <= 8 && it.all(Char::isDigit)) change(it.digits())
        },
        modifier = Modifier.fillMaxWidth(),
        label = { Text(title) },
        singleLine = !multi,
        minLines = if (multi) 3 else 1,
        keyboardOptions =
            androidx.compose.foundation.text.KeyboardOptions(
                keyboardType =
                    if (number) androidx.compose.ui.text.input.KeyboardType.Number
                    else androidx.compose.ui.text.input.KeyboardType.Text
            ),
        shape = RoundedCornerShape(16.dp),
        textStyle =
            LocalTextStyle.current.copy(
                fontFamily = font,
                textDirection = TextDirection.ContentOrRtl,
            ),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedBorderColor = Color(0xffb9dbe9),
                unfocusedContainerColor = Color.White,
                focusedContainerColor = Color.White,
            ),
    )
}

@Composable
fun Sheet(title: String, close: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    Dialog(close, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
            Column(
                Modifier.fillMaxWidth(.94f)
                    .widthIn(max = 530.dp)
                    .fillMaxHeight(.92f)
                    .clip(RoundedCornerShape(26.dp))
                    .background(Color(0xfff5fcff))
                    .imePadding()
                    .padding(16.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(Modifier.weight(1f)) { Title(title, size = 19) }
                    TextButton(onClick = close) { Text("بستن") }
                }
                Column(
                    Modifier.verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                    content = content,
                )
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Picker(
    label: String,
    list: List<String>,
    index: Int,
    icons: List<Int> = emptyList(),
    onSelect: (Int) -> Unit,
) {
    var show by remember { mutableStateOf(false) }
    val reveal = remember { BringIntoViewRequester() }
    LaunchedEffect(show) {
        if (show) {
            delay(280)
            reveal.bringIntoView()
        }
    }
    Column(Modifier.bringIntoViewRequester(reveal)) {
        Row(
            Modifier.fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color.White)
                .border(1.dp, if (show) Teal else Color(0xffcee6f2), RoundedCornerShape(16.dp))
                .clickable { show = !show }
                .padding(9.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Tile(
                icons.getOrNull(index) ?: R.drawable.books,
                paper[(index.coerceAtLeast(0)) % 6],
                34,
            )
            Column(Modifier.weight(1f)) {
                Hint(label)
                Text(
                    list.getOrNull(index) ?: list.first(),
                    color = Teal,
                    fontWeight = FontWeight.Bold,
                )
            }
            Text("⌄", Modifier.rotate(if (show) 180f else 0f), fontSize = 22.sp, color = Teal)
        }
        AnimatedVisibility(show) {
            Column(
                Modifier.padding(vertical = 5.dp)
                    .shadow(3.dp, RoundedCornerShape(20.dp))
                    .background(Color.White)
                    .heightIn(max = 340.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(vertical = 5.dp)
            ) {
                list.forEachIndexed { i, name ->
                    Row(
                        Modifier.fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 3.dp)
                            .clip(RoundedCornerShape(15.dp))
                            .background(if (i == index) Mint else paper[i % 6].copy(.45f))
                            .clickable {
                                show = false
                                onSelect(i)
                            }
                            .padding(9.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Tile(icons.getOrNull(i) ?: R.drawable.books, paper[i % 6], 36)
                        Text(name, Modifier.weight(1f), fontWeight = FontWeight.Bold, color = Ink)
                        if (i == index) Art(R.drawable.done, 21)
                    }
                }
            }
        }
    }
}

@Composable
fun Confirm(text: String, close: () -> Unit, yes: () -> Unit) {
    AlertDialog(
        onDismissRequest = close,
        title = { Title("تأیید حذف") },
        text = { Text(text) },
        confirmButton = {
            Action("حذف", danger = true) {
                yes()
                close()
            }
        },
        dismissButton = { Action("انصراف") { close() } },
        containerColor = Color.White,
    )
}

@Composable
fun Empty(text: String, id: Int = R.drawable.sprout) {
    Column(
        Modifier.fillMaxWidth().padding(14.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Art(id, 70)
        Text(text, color = Muted, textAlign = TextAlign.Center)
    }
}
