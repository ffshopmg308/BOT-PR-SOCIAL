package com.example.service

import kotlin.math.roundToInt

data class OverlayBounds(
    val x: Int,
    val y: Int
)

object OverlayPositionCalculator {

    fun clamp(
        x: Int,
        y: Int,
        panelWidth: Int,
        panelHeight: Int,
        screenWidth: Int,
        screenHeight: Int,
        topInset: Int = 48,
        bottomInset: Int = 48,
        sideMargin: Int = 12
    ): OverlayBounds {
        val maxX = (screenWidth - panelWidth - sideMargin).coerceAtLeast(sideMargin)
        val maxY = (screenHeight - panelHeight - bottomInset).coerceAtLeast(topInset)
        return OverlayBounds(
            x = x.coerceIn(sideMargin, maxX),
            y = y.coerceIn(topInset, maxY)
        )
    }

    fun rescaleForRotation(
        oldX: Int,
        oldY: Int,
        oldScreenWidth: Int,
        oldScreenHeight: Int,
        newScreenWidth: Int,
        newScreenHeight: Int,
        panelWidth: Int,
        panelHeight: Int
    ): OverlayBounds {
        if (oldScreenWidth <= 0 || oldScreenHeight <= 0) {
            return clamp(oldX, oldY, panelWidth, panelHeight, newScreenWidth, newScreenHeight)
        }
        val ratioX = oldX.toFloat() / oldScreenWidth.toFloat()
        val ratioY = oldY.toFloat() / oldScreenHeight.toFloat()
        val projectedX = (ratioX * newScreenWidth).roundToInt()
        val projectedY = (ratioY * newScreenHeight).roundToInt()
        return clamp(projectedX, projectedY, panelWidth, panelHeight, newScreenWidth, newScreenHeight)
    }
}
