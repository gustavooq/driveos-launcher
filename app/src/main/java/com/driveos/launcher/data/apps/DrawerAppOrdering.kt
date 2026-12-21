package com.driveos.launcher.data.apps

import com.driveos.launcher.data.model.AppInfo

object DrawerAppOrdering {

    fun visibleAndOrdered(
        allApps: List<AppInfo>,
        hiddenComponents: Set<String>,
        customOrder: List<String>
    ): List<AppInfo> {
        val visible = allApps.filterNot { it.componentName in hiddenComponents }
        if (customOrder.isEmpty()) return visible

        val indexByComponent = customOrder.withIndex().associate { (idx, comp) -> comp to idx }
        val inOrder = visible
            .filter { it.componentName in indexByComponent }
            .sortedBy { indexByComponent[it.componentName] }
        val remaining = visible.filterNot { it.componentName in indexByComponent }
        return inOrder + remaining
    }

    fun swapItems(
        currentList: List<String>,
        fromIndex: Int,
        toIndex: Int
    ): List<String> {
        if (fromIndex == toIndex ||
            fromIndex !in currentList.indices ||
            toIndex !in currentList.indices
        ) {
            return currentList
        }
        val mutable = currentList.toMutableList()
        val moved = mutable.removeAt(fromIndex)
        mutable.add(toIndex, moved)
        return mutable
    }
}
