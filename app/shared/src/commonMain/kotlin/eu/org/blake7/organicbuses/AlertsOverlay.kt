package eu.org.blake7.organicbuses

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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import eu.org.blake7.organicbuses.core.Route
import eu.org.blake7.organicbuses.core.ServiceAlert

private val AlertText = Color(0xFFFFE0B2)
private val AlertBody = Color(0xFFD7C7B0)
private val AlertAmber = Color(0xFFFFC107)

@Composable
internal fun AlertsOverlay(alerts: List<ServiceAlert>, routes: List<Route>, onClose: () -> Unit) {
    Surface(Modifier.fillMaxSize(), color = Color(0xFF0B0F14)) {
        Column(Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 4.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onClose) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = LocalAppStrings.current.back, tint = Color.White)
                }
                Column(Modifier.weight(1f)) {
                    Text(LocalAppStrings.current.serviceAlerts, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 20.sp)
                    Text(
                        "${alerts.size} active alert${if (alerts.size == 1) "" else "s"}",
                        color = Muted,
                        fontSize = 12.sp,
                    )
                }
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF1D2630)))
            if (alerts.isEmpty()) {
                Text(
                    LocalAppStrings.current.noActiveAlerts,
                    color = Muted,
                    modifier = Modifier.padding(20.dp),
                )
            } else {
                Column(
                    Modifier.fillMaxWidth().weight(1f).verticalScroll(rememberScrollState()).padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    alerts.forEach { alert ->
                        Column(
                            Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp))
                                .background(Color(0xFF1B150D)).padding(14.dp),
                        ) {
                            Row(verticalAlignment = Alignment.Top) {
                                Icon(
                                    Icons.Filled.Warning,
                                    contentDescription = null,
                                    tint = AlertAmber,
                                    modifier = Modifier.size(20.dp).padding(top = 1.dp),
                                )
                                Spacer(Modifier.width(8.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        alert.header.ifBlank { LocalAppStrings.current.serviceAlert },
                                        color = AlertText,
                                        fontWeight = FontWeight.Bold,
                                        fontSize = 15.sp,
                                    )
                                    val effect = alert.effect.replace('_', ' ').lowercase()
                                        .replaceFirstChar { it.uppercase() }
                                    if (effect.isNotBlank() && effect != "LocalAppStrings.current.unknownEffect") {
                                        Text(effect, color = AlertAmber, fontWeight = FontWeight.Bold, fontSize = 11.sp)
                                    }
                                }
                            }
                            if (alert.description.isNotBlank()) {
                                Spacer(Modifier.height(8.dp))
                                Text(alert.description, color = AlertBody, fontSize = 13.sp)
                            }
                            val matched = routes.filter { r -> r.id in alert.routeIds || r.shortName in alert.routeIds }
                            if (matched.isNotEmpty()) {
                                Spacer(Modifier.height(10.dp))
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                    matched.take(6).forEach { RouteBadge(it) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
