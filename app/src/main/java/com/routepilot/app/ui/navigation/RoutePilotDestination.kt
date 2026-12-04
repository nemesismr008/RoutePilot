package com.routepilot.app.ui.navigation

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Book
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Route
import androidx.compose.ui.graphics.vector.ImageVector

enum class BottomNavTab(
    val route: String,
    val label: String,
    val icon: ImageVector
) {
    HOME("home", "Home", Icons.Outlined.Home),
    ROUTES("routes", "Routes", Icons.Outlined.Route),
    ADDRESS_BOOK("address_book", "Address Book", Icons.Outlined.Book)
}

object RoutePilotDestinations {
    const val HOME = "home"
    const val ROUTES = "routes"
    const val ADDRESS_BOOK = "address_book"

    const val CREATE_ROUTE = "create_route?editRouteId={editRouteId}"
    fun createRoute(editRouteId: Long? = null): String =
        if (editRouteId != null) "create_route?editRouteId=$editRouteId" else "create_route"

    const val ROUTE_DETAIL = "route_detail/{routeId}"
    fun routeDetail(routeId: Long): String = "route_detail/$routeId"

    const val CREATE_STOP = "create_stop?routeId={routeId}&stopId={stopId}&contactId={contactId}&useCurrentLocation={useCurrentLocation}"
    fun createStop(
        routeId: Long? = null,
        stopId: Long? = null,
        contactId: Long? = null,
        useCurrentLocation: Boolean = false
    ): String {
        val params = buildList {
            if (routeId != null) add("routeId=$routeId")
            if (stopId != null) add("stopId=$stopId")
            if (contactId != null) add("contactId=$contactId")
            if (useCurrentLocation) add("useCurrentLocation=true")
        }
        return if (params.isEmpty()) "create_stop" else "create_stop?${params.joinToString("&")}"
    }

    const val OPTIMIZE_ROUTE = "optimize_route/{routeId}"
    fun optimizeRoute(routeId: Long): String = "optimize_route/$routeId"

    const val IMPORT_STOPS = "import_stops?targetRouteId={targetRouteId}"
    fun importStops(targetRouteId: Long? = null): String =
        if (targetRouteId != null) "import_stops?targetRouteId=$targetRouteId" else "import_stops"

    const val FAVORITE_STOPS = "favorite_stops"
    const val REPORTS = "reports"
    const val BACKUP_RESTORE = "backup_restore"
    const val SETTINGS = "settings"
    const val MESSAGE_TEMPLATES = "message_templates"
    const val HELP = "help"

    const val PROOF_OF_DELIVERY = "proof_of_delivery/{routeId}/{stopId}"
    fun proofOfDelivery(routeId: Long, stopId: Long): String = "proof_of_delivery/$routeId/$stopId"

    const val BARCODE_SCANNER = "barcode_scanner?routeId={routeId}"
    fun barcodeScanner(routeId: Long? = null): String =
        if (routeId != null) "barcode_scanner?routeId=$routeId" else "barcode_scanner"
}
