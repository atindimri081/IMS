package com.ims.mobile.data.local.db.converter

import androidx.room.TypeConverter
import java.math.BigDecimal
import java.math.RoundingMode

class Converters {
    @TypeConverter
    fun paiseToBigDecimal(paise: Long?): BigDecimal? {
        return paise?.let {
            BigDecimal(it).divide(BigDecimal(100), 2, RoundingMode.HALF_UP)
        }
    }

    @TypeConverter
    fun bigDecimalToPaise(amount: BigDecimal?): Long? {
        return amount?.multiply(BigDecimal(100))?.setScale(0, RoundingMode.HALF_UP)?.longValueExact()
    }
}
