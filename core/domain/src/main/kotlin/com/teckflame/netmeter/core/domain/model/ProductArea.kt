package com.teckflame.netmeter.core.domain.model

/**
 * Product metadata for one dashboard area (FR-DASH-001).
 *
 * This is a description of the product, not monitoring output. It carries no scores, counts, or results.
 */
data class ProductArea(
    val id: ProductAreaId,
    val availability: Availability,
)
