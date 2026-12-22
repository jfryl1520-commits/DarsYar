package ir.darsyar.ui

import android.icu.util.Calendar
import android.icu.util.TimeZone
import android.icu.util.ULocale
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.*
import androidx.compose.ui.draw.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.*
import ir.darsyar.R
import ir.darsyar.domain.*
import java.time.*

private val months = "فروردین اردیبهشت خرداد تیر مرداد شهریور مهر آبان آذر دی بهمن اسفند".split(" ")
private val weekdays = "شنبه یکشنبه دوشنبه سه‌شنبه چهارشنبه پنجشنبه جمعه".split(" ")

// The stored value is a civil day, independent of the device's UTC offset.
internal data class Solar(val year: Int, val month: Int, val day: Int) {
    companion object {
        private fun calendar() =
            Calendar.getInstance(TimeZone.getTimeZone("UTC"), ULocale("fa_IR@calendar=persian"))

        fun from(epoch: Long): Solar =
            calendar().run {
                timeInMillis = epoch * 86400000L
                Solar(get(Calendar.YEAR), get(Calendar.MONTH) + 1, get(Calendar.DAY_OF_MONTH))
            }
    }

    fun epoch() =
        calendar().run {
            clear()
            set(year, month - 1, day)
            timeInMillis / 86400000L
        }

    fun next(delta: Int): Solar {
        val n = year * 12 + month - 1 + delta
        return Solar(Math.floorDiv(n, 12), Math.floorMod(n, 12) + 1, 1)
    }

    fun length() = (next(1).epoch() - copy(day = 1).epoch()).toInt()

    fun label() = "${day.fa()} ${months[month-1]} ${year.fa()}"
}

private fun weekIndex(epoch: Long) = (LocalDate.ofEpochDay(epoch).dayOfWeek.value + 1) % 7

private fun two(n: Int) = n.toString().padStart(2, '0')

private fun displayTime(n: Int) = "\u200e${two(n/60).fa()}:${two(n%60).fa()}\u200e"

private fun stamp(epoch: Long, minute: Int?) =
    Solar.from(epoch).label() + (minute?.let { "  •  " + displayTime(it) } ?: "")

@Composable
fun ExamBadge(b: Book) {
    val date = b.exam ?: return
    val current = clock.current / 60000
    val now =
        remember(current) { Instant.ofEpochMilli(current * 60000).atZone(ZoneId.systemDefault()) }
    Column(
        Modifier.fillMaxWidth().background(Sun, RoundedCornerShape(14.dp)).padding(6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(
            remember(date, b.examMinute) { stamp(date, b.examMinute) },
            color = Ink,
            fontSize = 13.sp,
            lineHeight = 19.sp,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center,
        )
        Text(
            b.countdown(now.toLocalDate(), now.hour * 60 + now.minute),
            color = Color(0xff96420b),
            fontSize = 12.sp,
            lineHeight = 18.sp,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun ExamPicker(date: Long?, minute: Int?, update: (Long?, Int?) -> Unit) {
    var open by rememberSaveable { mutableStateOf(false) }
    Row(
        Modifier.fillMaxWidth()
            .clip(RoundedCornerShape(19.dp))
            .background(Sky)
            .clickable { open = true }
            .padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Tile(R.drawable.nav_review, Color.White, 48)
        Column(Modifier.weight(1f)) {
            Text("تاریخ و ساعت امتحان", fontWeight = FontWeight.Bold, color = Ink)
            Hint(if (date == null) "انتخاب روز شمسی و ساعت" else stamp(date, minute))
        }
        Art(R.drawable.pencil, 24)
    }
    if (open) {
        val today = remember { LocalDate.now().toEpochDay() }
        var selected by rememberSaveable { mutableLongStateOf(date ?: today) }
        val pick = remember(selected) { Solar.from(selected) }
        var cursor by rememberSaveable { mutableLongStateOf(pick.copy(day = 1).epoch()) }
        val month = remember(cursor) { Solar.from(cursor) }
        var chooser by rememberSaveable { mutableStateOf(false) }
        var hour by rememberSaveable { mutableStateOf(minute?.let { two(it / 60) } ?: "") }
        var min by rememberSaveable { mutableStateOf(minute?.let { two(it % 60) } ?: "") }
        val h = hour.toIntOrNull()
        val m = min.toIntOrNull()
        val invalid =
            (hour.isNotEmpty() || min.isNotEmpty()) &&
                (h == null || m == null || h !in 0..23 || m !in 0..59)
        val time = if (invalid || h == null || m == null) null else h * 60 + m
        fun goToday() {
            selected = today
            cursor = Solar.from(today).copy(day = 1).epoch()
            chooser = false
        }
        Sheet("برنامهٔ امتحان", { open = false }) {
            Row(
                Modifier.fillMaxWidth().background(Mint, RoundedCornerShape(19.dp)).padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(9.dp),
            ) {
                Art(R.drawable.nav_review, 42)
                Column(Modifier.weight(1f)) {
                    Text(
                        weekdays[weekIndex(selected)] + "، " + pick.label(),
                        color = Ink,
                        fontWeight = FontWeight.Bold,
                    )
                    Hint(
                        if (time == null) "بدون ساعت" else "ساعت " + displayTime(time),
                        Color(0xff006857),
                    )
                }
            }
            Column(
                Modifier.fillMaxWidth()
                    .background(Color.White, RoundedCornerShape(20.dp))
                    .padding(6.dp)
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    val jump = if (chooser) 12 else 1
                    IconButton(
                        onClick = { cursor = month.next(-jump).epoch() },
                        modifier =
                            Modifier.semantics {
                                contentDescription = if (chooser) "سال قبل" else "ماه قبل"
                            },
                    ) {
                        Text("→", fontSize = 22.sp, color = Ink)
                    }
                    TextButton({ chooser = !chooser }, Modifier.weight(1f)) {
                        Text(
                            if (chooser) month.year.fa()
                            else months[month.month - 1] + " " + month.year.fa() + " ⌄",
                            color = Ink,
                            fontWeight = FontWeight.Bold,
                            fontSize = 17.sp,
                        )
                    }
                    IconButton(
                        onClick = { cursor = month.next(jump).epoch() },
                        modifier =
                            Modifier.semantics {
                                contentDescription = if (chooser) "سال بعد" else "ماه بعد"
                            },
                    ) {
                        Text("←", fontSize = 22.sp, color = Ink)
                    }
                }
                if (chooser) {
                    for (row in 0..3) Row(Modifier.fillMaxWidth()) {
                        for (col in 1..3) {
                            val i = row * 3 + col
                            TextButton(
                                {
                                    cursor = month.copy(month = i).epoch()
                                    chooser = false
                                },
                                Modifier.weight(1f)
                                    .background(
                                        if (i == month.month) Mint else Color.Transparent,
                                        RoundedCornerShape(12.dp),
                                    ),
                            ) {
                                Text(months[i - 1], color = Ink, fontSize = 13.sp)
                            }
                        }
                    }
                } else {
                    Row {
                        listOf("ش", "ی", "د", "س", "چ", "پ", "ج").forEachIndexed { i, t ->
                            Text(
                                t,
                                Modifier.weight(1f),
                                textAlign = TextAlign.Center,
                                color = if (i == 6) Danger else Muted,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                    }
                    val offset = weekIndex(cursor)
                    val count = remember(cursor) { month.length() }
                    repeat((offset + count + 6) / 7) { r ->
                        Row {
                            repeat(7) { c ->
                                val d = r * 7 + c - offset
                                if (d !in 0 until count) Spacer(Modifier.weight(1f))
                                else {
                                    val value = cursor + d
                                    val chosen = value == selected
                                    val shape = RoundedCornerShape(12.dp)
                                    Box(
                                        Modifier.weight(1f)
                                            .heightIn(min = 41.dp)
                                            .padding(2.dp)
                                            .clip(shape)
                                            .background(
                                                when {
                                                    chosen -> Color(0xff007c6b)
                                                    c == 6 -> Peach
                                                    else -> Color(0xffedf8ff)
                                                }
                                            )
                                            .then(
                                                if (value == today)
                                                    Modifier.border(2.dp, Color(0xffffb343), shape)
                                                else Modifier
                                            )
                                            .semantics {
                                                this.selected = chosen
                                                contentDescription =
                                                    weekdays[c] +
                                                        " " +
                                                        month.copy(day = d + 1).label()
                                            }
                                            .clickable { selected = value }
                                            .testTag("solarDay${d+1}"),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Text(
                                            (d + 1).fa(),
                                            color =
                                                if (chosen) Color.White
                                                else if (c == 6) Danger else Ink,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = 15.sp,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    TextButton({ goToday() }) {
                        Text("امروز", color = Teal, fontWeight = FontWeight.Bold)
                    }
                    TextButton({
                        chooser = false
                        cursor = pick.copy(day = 1).epoch()
                    }) {
                        Text("روز انتخابی", color = Ink)
                    }
                }
            }
            Panel(bg = Sun) {
                Title("ساعت امتحان", R.drawable.recent, 17)
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement =
                            Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TimeBox("ساعت", "examHour", hour) { hour = it }
                        Text(":", fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        TimeBox("دقیقه", "examMinute", min) { min = it }
                    }
                }
                if (invalid) Hint("ساعت ۰ تا ۲۳ و دقیقه ۰ تا ۵۹ را کامل کن.", Danger)
                Row(
                    Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    for (t in listOf(480, 600, 840, 960)) Action(displayTime(t), time == t) {
                        hour = two(t / 60)
                        min = two(t % 60)
                    }
                    Action("بدون ساعت") {
                        hour = ""
                        min = ""
                    }
                }
            }
            if (!invalid)
                Action("تأیید تاریخ و ساعت", true, R.drawable.done, Modifier.fillMaxWidth()) {
                    update(selected, time)
                    open = false
                }
            if (date != null)
                Action("حذف زمان امتحان", danger = true, mod = Modifier.fillMaxWidth()) {
                    update(null, null)
                    open = false
                }
        }
    }
}

@Composable
private fun TimeBox(label: String, tag: String, text: String, change: (String) -> Unit) {
    OutlinedTextField(
        text.fa(),
        { s -> if (s.length <= 2 && s.all(Char::isDigit)) change(s.digits()) },
        modifier = Modifier.width(92.dp).testTag(tag),
        label = { Text(label, fontFamily = font) },
        placeholder = { Text("ــ") },
        singleLine = true,
        shape = RoundedCornerShape(15.dp),
        colors =
            OutlinedTextFieldDefaults.colors(
                unfocusedContainerColor = Color.White,
                focusedContainerColor = Color.White,
            ),
        textStyle =
            LocalTextStyle.current.copy(
                fontFamily = font,
                fontSize = 19.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
            ),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
    )
}
