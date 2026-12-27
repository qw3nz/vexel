package github.qwenz.vexel.ui.projects

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import github.qwenz.vexel.ui.common.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import github.qwenz.vexel.i18n.trOr
import github.qwenz.vexel.ui.common.Text
import github.qwenz.vexel.ui.common.WinButtonBox
import github.qwenz.vexel.ui.common.WinFooter
import github.qwenz.vexel.ui.common.WinFrame
import kotlinx.coroutines.delay
import kotlin.random.Random

private class ChaosWin(val id: Int, val title: String, val body: String, val ok: String, val no: String, val fx: Float, val fy: Float)

/**
 * Режим Windows 11: время от времени поверх приложения вылезают ненастоящие окна с ошибками и 'угрозами'.
 * Их можно таскать за заголовок, сворачивать, разворачивать и закрывать; одновременно не больше четырёх. Касания мимо окон не перехватываются.
 */
@Composable
internal fun WinChaos() {
    val wins = remember { mutableStateListOf<ChaosWin>() }
    LaunchedEffect(Unit) {
        val msgs = listOf(
            arrayOf(trOr("win_c1_t", "Защитник Windows"), trOr("win_c1_b", "Обнаружена угроза: Trojan:Win32/Manul.A. Рекомендуемое действие: погладить."), trOr("win_c1_ok", "Погладить"), trOr("win_c1_no", "Игнорировать")),
            arrayOf(trOr("win_c2_t", "Ошибка 0x80070057"), trOr("win_c2_b", "Не удалось выполнить операцию. Попробуйте ещё раз, а потом ещё раз."), "OK", ""),
            arrayOf(trOr("win_c3_t", "Активация Windows"), trOr("win_c3_b", "Срок действия вашей лицензии Vexel истёк 1 января 1970 года."), trOr("win_c3_ok", "Активировать"), trOr("win_c3_no", "Позже")),
            arrayOf(trOr("win_c4_t", "Центр обновления Windows"), trOr("win_c4_b", "Устанавливается обновление 1 из 9999 (0%). Не выключайте телефон, не трогайте телефон, не думайте о телефоне."), "OK", ""),
            arrayOf(trOr("win_c5_t", "Скрепыш"), trOr("win_c5_b", "Похоже, вы рисуете прямоугольник. Нужна помощь с прямоугольником?"), trOr("win_c5_ok", "Да"), trOr("win_c5_no", "Конечно да")),
            arrayOf(trOr("win_c6_t", "Диспетчер задач"), trOr("win_c6_b", "Vexel не отвечает. Тараканы используют 100% интерфейса."), trOr("win_c6_ok", "Снять задачу"), trOr("win_c6_no", "Подождать")),
            arrayOf(trOr("win_c7_t", "Microsoft Edge"), trOr("win_c7_b", "Ваш телефон хочет стать Edge. Вы согласны? Вы не можете не согласиться."), trOr("win_c7_ok", "Согласен"), ""),
            arrayOf(trOr("win_c8_t", "Проводник"), trOr("win_c8_b", "Для удаления проекта нужно разрешение от Администраторов. Администраторы - это Margy и MargyT."), "OK", trOr("win_c8_no", "Отмена")),
        )
        var n = 0
        delay(6000)
        while (true) {
            if (wins.size < 4) {
                val m = msgs[Random.nextInt(msgs.size)]
                wins.add(ChaosWin(n++, m[0], m[1], m[2], m[3], Random.nextFloat(), Random.nextFloat()))
            }
            delay(14000L + Random.nextLong(16000L))
        }
    }
    BoxWithConstraints(Modifier.fillMaxSize()) {
        val w = 290.dp
        for (cw in wins) key(cw.id) {
            WinFrame(
                title = cw.title, onClose = { wins.remove(cw) },
                modifier = Modifier.padding(start = (maxWidth - w).coerceAtLeast(0.dp) * cw.fx, top = maxHeight * (0.1f + 0.5f * cw.fy)).width(w),
            ) {
                Column(Modifier.padding(16.dp)) {
                    Text(cw.body, style = MaterialTheme.typography.bodyMedium)
                }
                WinFooter {
                    if (cw.no.isNotEmpty()) WinButtonBox(false) { TextButton({ wins.remove(cw) }) { Text(cw.no) } }
                    WinButtonBox(true) { TextButton({ wins.remove(cw) }) { Text(cw.ok) } }
                }
            }
        }
    }
}
