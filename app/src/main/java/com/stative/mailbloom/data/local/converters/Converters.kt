package com.stative.mailbloom.data.local.converters

import androidx.room.TypeConverter
import com.stative.mailbloom.data.local.entity.ConnectionSecurity
import com.stative.mailbloom.data.local.entity.FolderType
import com.stative.mailbloom.data.local.entity.RuleMatchField
import com.stative.mailbloom.data.local.entity.RuleMatchType
import com.stative.mailbloom.data.local.entity.SwipeAction
import com.stative.mailbloom.discovery.AuthKind

/** Room [TypeConverter]s for the enums used across the local persistence entities. */
class Converters {

    @TypeConverter
    fun fromConnectionSecurity(value: ConnectionSecurity): String = value.name

    @TypeConverter
    fun toConnectionSecurity(value: String): ConnectionSecurity = ConnectionSecurity.valueOf(value)

    @TypeConverter
    fun fromAuthKind(value: AuthKind): String = value.name

    @TypeConverter
    fun toAuthKind(value: String): AuthKind = AuthKind.valueOf(value)

    @TypeConverter
    fun fromFolderType(value: FolderType): String = value.name

    @TypeConverter
    fun toFolderType(value: String): FolderType = FolderType.valueOf(value)

    @TypeConverter
    fun fromRuleMatchField(value: RuleMatchField): String = value.name

    @TypeConverter
    fun toRuleMatchField(value: String): RuleMatchField = RuleMatchField.valueOf(value)

    @TypeConverter
    fun fromRuleMatchType(value: RuleMatchType): String = value.name

    @TypeConverter
    fun toRuleMatchType(value: String): RuleMatchType = RuleMatchType.valueOf(value)

    @TypeConverter
    fun fromSwipeAction(value: SwipeAction): String = value.name

    @TypeConverter
    fun toSwipeAction(value: String): SwipeAction = SwipeAction.valueOf(value)
}
