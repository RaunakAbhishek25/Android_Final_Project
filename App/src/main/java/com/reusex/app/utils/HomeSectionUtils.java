package com.reusex.app.utils;

import com.reusex.app.models.Product;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Splits approved marketplace products into non-repetitive Home screen sections.
 */
public final class HomeSectionUtils {

    private HomeSectionUtils() {}

    public static final class Sections {
        public final List<Product> featured = new ArrayList<>();
        public final List<Product> recent = new ArrayList<>();
        public final List<Product> recommended = new ArrayList<>();
        public final List<Product> popular = new ArrayList<>();
    }

    public static Sections buildSections(List<Product> approvedProducts) {
        Sections out = new Sections();
        if (approvedProducts == null || approvedProducts.isEmpty()) {
            return out;
        }

        out.recent.addAll(approvedProducts);

        for (Product p : approvedProducts) {
            if (p != null && p.isFeatured()) {
                out.featured.add(p);
            }
        }

        // Avoid repeating the exact same single product across Popular/Recommended when inventory is small
        if (approvedProducts.size() >= 2) {
            out.recommended.addAll(approvedProducts);
            Collections.shuffle(out.recommended);
            if (out.recommended.get(0).getProductId() != null
                    && out.recommended.get(0).getProductId().equals(out.recent.get(0).getProductId())) {
                Collections.swap(out.recommended, 0, 1);
            }

            for (Product p : approvedProducts) {
                if (p != null && p.getViewCount() > 0) {
                    out.popular.add(p);
                }
            }
            Collections.sort(out.popular, (a, b) -> Long.compare(b.getViewCount(), a.getViewCount()));
        }

        return out;
    }
}
