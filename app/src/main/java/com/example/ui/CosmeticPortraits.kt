package com.example.ui

import androidx.annotation.DrawableRes
import com.example.R
import com.example.game.core.CosmeticTier
import com.example.game.data.WorldTier

@DrawableRes
fun CosmeticTier.portraitDrawableRes(): Int = when (this) {
    CosmeticTier.BASIC,
    CosmeticTier.RED_HEADBAND -> R.drawable.img_xianxia_disciple_1796969041422
    CosmeticTier.ARMOR_HELMET -> R.drawable.img_xianxia_core_1796969041897
    CosmeticTier.ENERGY_CAPE -> R.drawable.img_xianxia_soul_1796969040907
    CosmeticTier.GLOW_AURA,
    CosmeticTier.GOLDEN_CROWN -> R.drawable.img_xianxia_immortal_1796969043618
}

@DrawableRes
fun WorldTier.portraitDrawableRes(): Int = when (this) {
    WorldTier.PHAM_GIOI -> R.drawable.img_xianxia_disciple_1796969041422
    WorldTier.TIEN_GIOI -> R.drawable.img_xianxia_core_1796969041897
    WorldTier.THAN_GIOI -> R.drawable.img_xianxia_soul_1796969040907
    WorldTier.HON_DON_HONG_MONG,
    WorldTier.VO_HAN_CANH -> R.drawable.img_xianxia_immortal_1796969043618
}
