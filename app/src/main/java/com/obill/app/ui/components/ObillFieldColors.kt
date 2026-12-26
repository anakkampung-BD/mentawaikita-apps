package com.obill.app.ui.components

import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import com.obill.app.ui.theme.BlueBrand
import com.obill.app.ui.theme.FieldOutline
import com.obill.app.ui.theme.PageBackground
import com.obill.app.ui.theme.TextSecondary

/** Warna OutlinedTextField agar border terlihat jelas di atas modal putih. */
@Composable
fun obillOutlinedFieldColors(
    containerColor: Color = PageBackground,
): TextFieldColors = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = BlueBrand,
    unfocusedBorderColor = FieldOutline,
    disabledBorderColor = FieldOutline.copy(alpha = 0.55f),
    errorBorderColor = Color(0xFFD32F2F),
    focusedLabelColor = BlueBrand,
    unfocusedLabelColor = TextSecondary,
    cursorColor = BlueBrand,
    focusedContainerColor = containerColor,
    unfocusedContainerColor = containerColor,
    disabledContainerColor = containerColor.copy(alpha = 0.7f),
)
