package kaasu_creator.model;

import java.math.BigDecimal;

/**
 * One row of the spending-insights aggregation: a category and the total
 * spent on it over a period. percentOfMax is presentation state (bar width
 * relative to the largest category) filled in by the controller.
 */
public class CategorySpend {
    private String category;
    private BigDecimal total;
    private int percentOfMax;

    public CategorySpend() {}

    public CategorySpend(String category, BigDecimal total) {
        this.category = category;
        this.total = total;
    }

    public String getCategory() {
        return category;
    }

    public void setCategory(String category) {
        this.category = category;
    }

    public BigDecimal getTotal() {
        return total;
    }

    public void setTotal(BigDecimal total) {
        this.total = total;
    }

    public int getPercentOfMax() {
        return percentOfMax;
    }

    public void setPercentOfMax(int percentOfMax) {
        this.percentOfMax = percentOfMax;
    }
}
