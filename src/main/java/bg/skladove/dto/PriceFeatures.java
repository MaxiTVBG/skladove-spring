package bg.skladove.dto;

import bg.skladove.enums.ClimateClass;

/**
 * Характеристиките на склад, от които моделът изчислява цената.
 * Височината, категорията и климатът може да липсват (null).
 */
public record PriceFeatures(Double area, Double height, String category, ClimateClass climate) {
}
