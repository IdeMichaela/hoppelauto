package com.github.idemichaela.hoppelauto.render

import com.github.idemichaela.hoppelauto.model.World

/** Farben einer Landschaft. */
class Theme private constructor(
    val skyTop: Int,
    val skyLow: Int,
    val far: Int,
    val farInk: Int,
    val near: Int,
    val nearInk: Int,
    val soil: Int,
    val soilDark: Int,
    val soilInk: Int,
    val grass: Int,
    val grassLight: Int,
    val grassInk: Int,
    val pebble: Int,
    val cloud: Int,
    val cloudInk: Int,
    val gorge: Int,
    val water: Int,
    val dust: Int,
) {
    companion object {
        private val themes = mapOf(
            World.MEADOW to Theme(
                0xFF8FD3F7.toInt(), 0xFFEAF8F3.toInt(), 0xFFB9E0C4.toInt(), 0xFFA3D2B2.toInt(), 0xFF9AD27B.toInt(), 0xFF7FBF62.toInt(),
                0xFF9C6B3F.toInt(), 0xFF855733.toInt(), 0xFF5E3D22.toInt(), 0xFF8CCB3F.toInt(), 0xFFB4E065.toInt(), 0xFF4B7F22.toInt(),
                0xFFB5875A.toInt(), 0xFFFFFFFF.toInt(), 0xFF9CCBE2.toInt(), 0xFF5E8F6B.toInt(), 0xFF3FA9E8.toInt(), 0xCCF4F4F0.toInt(),
            ),
            World.SNOW to Theme(
                0xFFA9D4F2.toInt(), 0xFFF1F9FE.toInt(), 0xFFDCEDF8.toInt(), 0xFFBFDAEA.toInt(), 0xFFC6E1F2.toInt(), 0xFFA5CBE2.toInt(),
                0xFF8FB6D0.toInt(), 0xFF7AA3C0.toInt(), 0xFF4F7894.toInt(), 0xFFF6FBFF.toInt(), 0xFFFFFFFF.toInt(), 0xFF86B4D0.toInt(),
                0xFFB9D6E8.toInt(), 0xFFFFFFFF.toInt(), 0xFFB5D3E6.toInt(), 0xFF7FAFCB.toInt(), 0xFF5CC0EE.toInt(), 0xE6FFFFFF.toInt(),
            ),
            World.MUD to Theme(
                0xFFB9CBD0.toInt(), 0xFFEDE9D8.toInt(), 0xFFBFC7A0.toInt(), 0xFFA6AF86.toInt(), 0xFFA3A968.toInt(), 0xFF878E50.toInt(),
                0xFF6F4A2B.toInt(), 0xFF5B3A20.toInt(), 0xFF3F2714.toInt(), 0xFF94683C.toInt(), 0xFFB58450.toInt(), 0xFF543419.toInt(),
                0xFF8C6440.toInt(), 0xFFF1F1EC.toInt(), 0xFFA9B6BA.toInt(), 0xFF6B5236.toInt(), 0xFF8A6238.toInt(), 0xDD7A5233.toInt(),
            ),
            World.NIGHT to Theme(
                0xFF16224F.toInt(), 0xFF4A5C97.toInt(), 0xFF2F416F.toInt(), 0xFF263660.toInt(), 0xFF2B4A5C.toInt(), 0xFF213C4B.toInt(),
                0xFF4B3A45.toInt(), 0xFF3D2F3A.toInt(), 0xFF241B25.toInt(), 0xFF3E7A4C.toInt(), 0xFF5C9A62.toInt(), 0xFF1E4430.toInt(),
                0xFF6A5560.toInt(), 0xFF5D6C9C.toInt(), 0xFF47558A.toInt(), 0xFF24404C.toInt(), 0xFF2A5FA8.toInt(), 0x99AAB4D0.toInt(),
            ),
            World.CITY to Theme(
                0xFF9CD6F5.toInt(), 0xFFF6EFE2.toInt(), 0xFFC3D6DC.toInt(), 0xFFADC3CB.toInt(), 0xFFA9CF93.toInt(), 0xFF8DB878.toInt(),
                0xFF8A7F78.toInt(), 0xFF746A64.toInt(), 0xFF4B4440.toInt(), 0xFF9AA1A9.toInt(), 0xFFC3C8CD.toInt(), 0xFF555B63.toInt(),
                0xFFA79C94.toInt(), 0xFFFFFFFF.toInt(), 0xFFA6C9DC.toInt(), 0xFF75808A.toInt(), 0xFF3FA9E8.toInt(), 0xCCE8E8E8.toInt(),
            ),
            World.UNDERWATER to Theme(
                0xFF2C8FC9.toInt(), 0xFF7FD6DE.toInt(), 0xFF3E9FC0.toInt(), 0xFF338CAC.toInt(), 0xFF2F86A3.toInt(), 0xFF27728C.toInt(),
                0xFFE3C48A.toInt(), 0xFFCFAE74.toInt(), 0xFF8F7443.toInt(), 0xFFF2DDA4.toInt(), 0xFFFBEDC6.toInt(), 0xFFA98B50.toInt(),
                0xFFF6E5BC.toInt(), 0xFF8FD8E8.toInt(), 0xFF5FB3CC.toInt(), 0xFF1F5F86.toInt(), 0xFF174A73.toInt(), 0x99E6FBFF.toInt(),
            ),
            World.CLOUDS to Theme(
                0xFF8EB8F5.toInt(), 0xFFFFE3EE.toInt(), 0xFFF6D3EA.toInt(), 0xFFE3B9D8.toInt(), 0xFFE9DCFA.toInt(), 0xFFCDBCE8.toInt(),
                0xFFE9E4F8.toInt(), 0xFFD9D1F0.toInt(), 0xFFA79CCB.toInt(), 0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFB4A8D8.toInt(),
                0xFFFFFFFF.toInt(), 0xFFFFFFFF.toInt(), 0xFFC9C2E6.toInt(), 0xFFCFE3FB.toInt(), 0xFFB9D6FA.toInt(), 0xE6FFFFFF.toInt(),
            ),
        )

        fun of(world: World) = themes.getValue(world)
    }
}
