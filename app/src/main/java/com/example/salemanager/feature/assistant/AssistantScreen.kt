package com.example.salemanager.feature.assistant

import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import com.example.salemanager.domain.VndFormat
import com.example.salemanager.domain.assistant.AssistantFailure
import com.example.salemanager.ui.components.ArrowUpVector
import com.example.salemanager.ui.components.CameraLineVector
import com.example.salemanager.ui.components.CategorySwatch
import com.example.salemanager.ui.components.GalleryLineVector
import com.example.salemanager.ui.components.HitasCard
import com.example.salemanager.ui.components.PhotoCaptureHelper
import com.example.salemanager.ui.components.SparkleVector
import com.example.salemanager.ui.components.StatusDot
import com.example.salemanager.ui.theme.HitasColors
import com.example.salemanager.ui.theme.TabularNumberStyle
import java.io.File

private val SuggestedPrompts = listOf(
    "Dây điện 2.5 còn bao nhiêu?",
    "Doanh thu hôm nay?",
    "Khách nào đang nợ?",
    "Hàng nào tồn âm?",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    onBack: () -> Unit,
    onOpenProduct: (String) -> Unit = {},
    onNavigate: (AssistantLink) -> Unit = { link ->
        if (link is AssistantLink.ProductDetail) onOpenProduct(link.productId)
    },
    autoLaunchCamera: Boolean = false,
    viewModel: AssistantViewModel = hiltViewModel(),
) {
    val state by viewModel.state.collectAsState()
    val context = LocalContext.current
    val listState = rememberLazyListState()

    var input by remember { mutableStateOf("") }
    var pendingImage by remember { mutableStateOf<ByteArray?>(null) }
    var pendingPhotoFile by remember { mutableStateOf<File?>(null) }
    var pendingPhotoUri by remember { mutableStateOf<android.net.Uri?>(null) }
    var launchedInitialCamera by rememberSaveable { mutableStateOf(false) }

    val cameraLauncher = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { ok ->
        val uri = pendingPhotoUri
        if (ok && uri != null) {
            pendingImage = PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = 1024, quality = 80)
        }
        pendingPhotoFile?.delete()
        pendingPhotoFile = null
        pendingPhotoUri = null
    }

    val galleryLauncher = rememberLauncherForActivityResult(ActivityResultContracts.GetContent()) { uri ->
        if (uri != null) {
            pendingImage = PhotoCaptureHelper.decodeAndEncodeJpeg(context, uri, maxEdge = 1024, quality = 80)
        }
    }

    LaunchedEffect(autoLaunchCamera) {
        if (autoLaunchCamera && !launchedInitialCamera) {
            launchedInitialCamera = true
            val (uri, file) = PhotoCaptureHelper.createTempImageUri(context)
            pendingPhotoFile = file
            pendingPhotoUri = uri
            cameraLauncher.launch(uri)
        }
    }

    LaunchedEffect(state.items.size, state.loading) {
        val target = state.items.size + (if (state.loading) 1 else 0)
        if (target > 0) {
            listState.animateScrollToItem(target - 1)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .testTag("assistant_screen")
            .background(MaterialTheme.colorScheme.background)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding(),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Trợ lý",
                style = MaterialTheme.typography.headlineLarge,
                color = HitasColors.Ink,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (state.items.isNotEmpty()) {
                    HeaderIconCircle(
                        icon = Icons.Default.Refresh,
                        contentDescription = "Cuộc trò chuyện mới",
                        onClick = {
                            viewModel.clear()
                            pendingImage = null
                        },
                    )
                }
                HeaderIconCircle(
                    icon = Icons.Default.Close,
                    contentDescription = "Đóng",
                    onClick = onBack,
                )
            }
        }

        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (state.items.isEmpty() && !state.loading) {
                item {
                    Spacer(Modifier.height(24.dp))
                    HitasCard {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(HitasColors.AccentTint),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = SparkleVector,
                                        contentDescription = null,
                                        tint = HitasColors.Accent,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                Column {
                                    Text("Hỏi nhanh kho hàng & doanh thu", style = MaterialTheme.typography.titleMedium)
                                    Text(
                                        text = "Còn ${state.remainingQuota} lượt AI hôm nay",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HitasColors.InkMuted,
                                    )
                                }
                            }

                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SuggestedPrompts.forEach { prompt ->
                                    Surface(
                                        onClick = { viewModel.send(prompt, null) },
                                        shape = RoundedCornerShape(20.dp),
                                        color = HitasColors.SurfaceMuted,
                                        border = BorderStroke(0.5.dp, HitasColors.Border),
                                    ) {
                                        Text(
                                            text = prompt,
                                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium),
                                            color = HitasColors.Ink,
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            items(state.items, key = { it.id }) { item ->
                when (item) {
                    is ChatItem.User -> UserChatBubble(item)
                    is ChatItem.Assistant -> AssistantChatBlock(
                        item = item,
                        onOpenProduct = onOpenProduct,
                        onNavigate = onNavigate,
                    )
                }
            }

            if (state.loading) {
                item {
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Surface(
                            shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
                            color = HitasColors.Surface,
                            border = BorderStroke(0.5.dp, HitasColors.Border),
                            shadowElevation = 2.dp,
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(14.dp),
                                    strokeWidth = 2.dp,
                                    color = HitasColors.Accent,
                                )
                                Text("Đang tra cứu...", style = MaterialTheme.typography.bodyMedium, color = HitasColors.InkMuted)
                            }
                        }
                    }
                }
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            pendingImage?.let { bytes ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.Start,
                ) {
                    PendingImagePreview(
                        bytes = bytes,
                        onRemove = { pendingImage = null },
                    )
                }
            }

            val canSend = (input.isNotBlank() || pendingImage != null) && !state.loading
            Surface(
                shape = RoundedCornerShape(28.dp),
                color = HitasColors.Surface,
                border = BorderStroke(0.5.dp, HitasColors.Border),
                shadowElevation = 6.dp,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    ComposerIconCircle(
                        icon = CameraLineVector,
                        contentDescription = "Chụp ảnh hàng",
                        onClick = {
                            val (uri, file) = PhotoCaptureHelper.createTempImageUri(context)
                            pendingPhotoFile = file
                            pendingPhotoUri = uri
                            cameraLauncher.launch(uri)
                        },
                    )
                    ComposerIconCircle(
                        icon = GalleryLineVector,
                        contentDescription = "Chọn ảnh từ thư viện",
                        onClick = { galleryLauncher.launch("image/*") },
                    )
                    BasicTextField(
                        value = input,
                        onValueChange = { input = it },
                        maxLines = 3,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            color = HitasColors.Ink,
                        ),
                        cursorBrush = SolidColor(HitasColors.Accent),
                        modifier = Modifier
                            .weight(1f)
                            .padding(horizontal = 4.dp, vertical = 6.dp),
                        decorationBox = { innerTextField ->
                            if (input.isEmpty()) {
                                Text(
                                    text = "Hỏi tồn kho, giá, công nợ",
                                    style = MaterialTheme.typography.bodyMedium.copy(
                                        fontSize = 14.sp,
                                        color = HitasColors.InkMuted,
                                    ),
                                )
                            }
                            innerTextField()
                        },
                    )
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable(
                                enabled = canSend,
                                role = Role.Button,
                                onClickLabel = "Gửi câu hỏi",
                            ) {
                                viewModel.send(input, pendingImage)
                                input = ""
                                pendingImage = null
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Surface(
                            shape = CircleShape,
                            color = if (canSend) HitasColors.Accent else HitasColors.SurfaceSubtle,
                            modifier = Modifier.size(40.dp),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = ArrowUpVector,
                                    contentDescription = "Gửi",
                                    tint = if (canSend) HitasColors.OnAccent else HitasColors.InkMuted,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        }
                    }
                }
            }

            Text(
                text = "Câu hỏi và ảnh được gửi tới Google Gemini. Không gửi số điện thoại khách.",
                style = MaterialTheme.typography.bodySmall,
                color = HitasColors.InkMuted,
                textAlign = TextAlign.Center,
            )
        }
    }
}

@Composable
private fun HeaderIconCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = HitasColors.Surface,
            border = BorderStroke(0.5.dp, HitasColors.Border),
            shadowElevation = 3.dp,
            modifier = Modifier.size(40.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = HitasColors.Ink,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun ComposerIconCircle(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
) {
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(role = Role.Button, onClickLabel = contentDescription, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            shape = CircleShape,
            color = HitasColors.SurfaceMuted,
            modifier = Modifier.size(38.dp),
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = contentDescription,
                    tint = HitasColors.Ink,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}

@Composable
private fun PendingImagePreview(bytes: ByteArray, onRemove: () -> Unit) {
    val bmp = remember(bytes) {
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
    } ?: return
    Box(modifier = Modifier.size(width = 84.dp, height = 80.dp)) {
        Image(
            bitmap = bmp,
            contentDescription = "Ảnh đính kèm",
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .padding(top = 8.dp, end = 8.dp)
                .size(72.dp)
                .clip(RoundedCornerShape(14.dp)),
        )
        Box(
            modifier = Modifier
                .align(Alignment.TopEnd)
                .size(32.dp)
                .clip(CircleShape)
                .clickable(role = Role.Button, onClickLabel = "Xóa ảnh đính kèm", onClick = onRemove),
            contentAlignment = Alignment.Center,
        ) {
            Surface(shape = CircleShape, color = HitasColors.Ink, modifier = Modifier.size(22.dp)) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        Icons.Default.Close,
                        contentDescription = "Xóa ảnh",
                        tint = HitasColors.OnAccent,
                        modifier = Modifier.size(12.dp),
                    )
                }
            }
        }
    }
}

@Composable
private fun UserChatBubble(item: ChatItem.User) {
    val bmp = remember(item.id, item.imageBytes) {
        item.imageBytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size)?.asImageBitmap() }
    }
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        Surface(
            shape = RoundedCornerShape(20.dp, 20.dp, 6.dp, 20.dp),
            color = HitasColors.Ink,
            shadowElevation = 2.dp,
            modifier = Modifier.widthIn(max = 280.dp),
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = if (bmp != null) 10.dp else 14.dp,
                    vertical = 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp,
                        contentDescription = "Ảnh đã gửi",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 180.dp)
                            .clip(RoundedCornerShape(14.dp)),
                    )
                }
                Text(
                    text = item.text,
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                        color = HitasColors.OnAccent,
                    ),
                    modifier = Modifier.padding(horizontal = if (bmp != null) 4.dp else 0.dp),
                )
            }
        }
    }
}

private val BoldMarkdownRegex = Regex("\\*\\*(.+?)\\*\\*")

private fun formatChatText(raw: String): AnnotatedString = buildAnnotatedString {
    var cursor = 0
    for (match in BoldMarkdownRegex.findAll(raw)) {
        if (match.range.first > cursor) {
            append(raw.substring(cursor, match.range.first))
        }
        withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
            append(match.groupValues[1])
        }
        cursor = match.range.last + 1
    }
    if (cursor < raw.length) {
        append(raw.substring(cursor))
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantChatBlock(
    item: ChatItem.Assistant,
    onOpenProduct: (String) -> Unit,
    onNavigate: (AssistantLink) -> Unit,
) {
    val isWarningNotice = item.usedFallback || item.failure != null
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        if (isWarningNotice) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = HitasColors.WarningTint,
                modifier = Modifier.fillMaxWidth(0.92f),
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = item.text,
                        style = MaterialTheme.typography.bodyMedium.copy(
                            fontSize = 14.sp,
                            color = HitasColors.OnWarningTint,
                            fontWeight = FontWeight.Medium,
                        ),
                    )
                    failureHint(item.failure)?.let { hint ->
                        Text(
                            text = hint,
                            style = MaterialTheme.typography.bodySmall.copy(
                                fontSize = 12.5.sp,
                                color = HitasColors.InkMuted,
                            ),
                        )
                    }
                }
            }
        } else {
            Surface(
                shape = RoundedCornerShape(20.dp, 20.dp, 20.dp, 6.dp),
                color = HitasColors.Surface,
                border = BorderStroke(0.5.dp, HitasColors.Border),
                shadowElevation = 2.dp,
                modifier = Modifier.widthIn(max = 300.dp),
            ) {
                Text(
                    text = formatChatText(item.text),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        fontSize = 14.sp,
                        color = HitasColors.Ink,
                    ),
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                )
            }
        }

        item.cards.forEach { card ->
            val rev = card.revenueData
            if (rev != null) {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = HitasColors.Surface,
                    border = BorderStroke(1.dp, HitasColors.Positive.copy(alpha = 0.28f)),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(0.92f),
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text(
                                text = rev.periodLabel,
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.OnPositiveTint,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f).padding(end = 8.dp),
                            )
                            Text(
                                text = "${rev.invoiceCount} hóa đơn",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.OnPositiveTint,
                                ),
                                maxLines = 1,
                                softWrap = false,
                            )
                        }
                        Row(verticalAlignment = Alignment.Bottom) {
                            Text(
                                text = VndFormat.format(rev.revenue),
                                style = TabularNumberStyle.copy(
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = HitasColors.Positive,
                                ),
                            )
                            Text(
                                text = " đ",
                                style = MaterialTheme.typography.titleSmall.copy(
                                    color = HitasColors.Positive,
                                    fontWeight = FontWeight.SemiBold,
                                ),
                                modifier = Modifier.padding(bottom = 3.dp),
                            )
                        }
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = HitasColors.PositiveTint,
                            ) {
                                Text(
                                    text = "Lời gộp ${VndFormat.format(rev.grossProfit)} đ",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = HitasColors.OnPositiveTint,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                )
                            }
                            if (rev.debtIssued > 0L) {
                                Surface(
                                    shape = RoundedCornerShape(999.dp),
                                    color = HitasColors.WarningTint,
                                ) {
                                    Text(
                                        text = "Nợ mới ${VndFormat.format(rev.debtIssued)} đ",
                                        style = MaterialTheme.typography.bodySmall.copy(
                                            color = HitasColors.OnWarningTint,
                                            fontWeight = FontWeight.SemiBold,
                                        ),
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                    )
                                }
                            }
                        }
                        Surface(
                            onClick = { onNavigate(AssistantLink.Overview) },
                            shape = RoundedCornerShape(14.dp),
                            color = HitasColors.PositiveTint,
                        ) {
                            Text(
                                text = "Xem trang doanh thu →",
                                style = MaterialTheme.typography.bodySmall.copy(
                                    color = HitasColors.OnPositiveTint,
                                    fontWeight = FontWeight.Bold,
                                ),
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                            )
                        }
                    }
                }
            } else {
                val targetLink = card.link ?: card.productId?.let { AssistantLink.ProductDetail(it) }
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = HitasColors.Surface,
                    border = BorderStroke(0.5.dp, HitasColors.Border),
                    shadowElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth(0.92f)
                        .then(
                            if (targetLink != null) {
                                Modifier.clip(RoundedCornerShape(18.dp)).clickable { onNavigate(targetLink) }
                            } else {
                                Modifier
                            },
                        ),
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        CategorySwatch(
                            category = card.title,
                            name = card.title,
                            size = 40.dp,
                            cornerRadius = 11.dp,
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp),
                        ) {
                            Text(
                                text = card.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = HitasColors.Ink,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (card.subtitle.isNotBlank()) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    StatusDot(color = HitasColors.Positive, size = 6.dp)
                                    Text(
                                        text = card.subtitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = HitasColors.InkMuted,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                        if (targetLink != null && card.linkLabel.isNotBlank()) {
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = HitasColors.AccentTint,
                            ) {
                                Text(
                                    text = "${card.linkLabel} →",
                                    style = MaterialTheme.typography.bodySmall.copy(
                                        color = HitasColors.OnAccentTint,
                                        fontWeight = FontWeight.SemiBold,
                                    ),
                                    maxLines = 1,
                                    softWrap = false,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                )
                            }
                        }
                    }
                }
            }
        }

        val quickLinks = buildList {
            if (item.cards.any { it.link is AssistantLink.ProductDetail }) {
                add(AssistantLink.Stock to "Mở Kho hàng →")
                add(AssistantLink.Purchase to "Nhập hàng →")
            }
            if (item.cards.any { it.link is AssistantLink.CustomerDetail }) {
                add(AssistantLink.Debts to "Mở Công nợ →")
            }
        }
        if (quickLinks.isNotEmpty()) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                quickLinks.forEach { (link, label) ->
                    Surface(
                        onClick = { onNavigate(link) },
                        shape = RoundedCornerShape(16.dp),
                        color = HitasColors.SurfaceMuted,
                        border = BorderStroke(0.5.dp, HitasColors.Border),
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.bodySmall.copy(
                                color = HitasColors.Accent,
                                fontWeight = FontWeight.SemiBold,
                            ),
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }
        }
    }
}

private fun failureHint(failure: AssistantFailure?): String? = when (failure) {
    AssistantFailure.Offline -> "Không có kết nối mạng. Kiểm tra Wi-Fi hoặc 4G rồi thử lại."
    AssistantFailure.Timeout -> "Máy chủ AI phản hồi quá lâu. Vui lòng thử lại sau ít giây."
    AssistantFailure.RateLimited -> "Máy chủ AI đang quá tải lượt gọi. Vui lòng thử lại sau ít phút."
    AssistantFailure.Unauthorized -> "Dịch vụ AI bị từ chối quyền (kiểm tra đã bật Firebase AI Logic và đã thêm App Check Debug Token trên Firebase Console)."
    AssistantFailure.InvalidResponse -> "Phản hồi AI không hợp lệ hoặc bị bộ lọc an toàn chặn. Hãy diễn đạt lại ngắn gọn hơn."
    is AssistantFailure.Server -> "Máy chủ AI đang gặp sự cố tạm thời. Vui lòng thử lại sau."
    is AssistantFailure.Unknown -> failure.message?.takeIf { it.isNotBlank() }?.let { "Chi tiết: $it" }
    null -> null
}
