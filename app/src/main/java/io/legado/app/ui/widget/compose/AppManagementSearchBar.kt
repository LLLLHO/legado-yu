package io.legado.app.ui.widget.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.legado.app.R

/**
 * 主题/顶栏/底栏/封面图集等管理页面共用的按名称实时搜索栏。
 */
@Composable
fun AppManagementSearchBar(
    query: String,
    onQueryChange: (String) -> Unit,
    palette: AppManagementPalette,
    modifier: Modifier = Modifier
) {
    val radius = palette.miuix.actionRadius ?: 12.dp
    val containerColor = Color(palette.settings.row)
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChange,
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 4.dp),
        placeholder = {
            Text(
                text = stringResource(R.string.search),
                color = palette.settings.secondaryText,
                fontSize = 14.sp
            )
        },
        leadingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = palette.settings.secondaryText
            )
        },
        trailingIcon = {
            if (query.isNotEmpty()) {
                IconButton(onClick = { onQueryChange("") }) {
                    Icon(
                        painter = painterResource(R.drawable.ic_clear),
                        contentDescription = stringResource(R.string.clear),
                        tint = palette.settings.secondaryText
                    )
                }
            }
        },
        singleLine = true,
        shape = RoundedCornerShape(radius),
        colors = OutlinedTextFieldDefaults.colors(
            focusedTextColor = palette.settings.primaryText,
            unfocusedTextColor = palette.settings.primaryText,
            cursorColor = palette.settings.accent,
            focusedBorderColor = palette.settings.accent,
            unfocusedBorderColor = palette.settings.divider,
            focusedContainerColor = containerColor,
            unfocusedContainerColor = containerColor,
            disabledContainerColor = containerColor
        )
    )
}

@Composable
fun AppManagementSearchEmptyHint(
    palette: AppManagementPalette,
    modifier: Modifier = Modifier,
    text: String = stringResource(R.string.search_no_result)
) {
    AppManagementCard(
        palette = palette,
        modifier = modifier.fillMaxWidth(),
        insidePadding = PaddingValues(horizontal = 16.dp, vertical = 20.dp)
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = text,
                color = palette.settings.secondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center
            )
        }
    }
}
