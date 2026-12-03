package com.itismob.s02.group5.animomap.ui.community;

import com.itismob.s02.group5.animomap.R;

final class CommunityDraft {
    private CommunityDraft() { }

    static String trim(String value) {
        return value.replaceAll("^[\\s\\p{Z}]+|[\\s\\p{Z}]+$", "");
    }

    static int validate(CommunityPostType type, String body, String name, PostLocation location) {
        if (type == null) return R.string.community_require_category;
        if (trim(body).isEmpty()) return R.string.community_require_description;
        if (type == CommunityPostType.POI_RECOMMENDATION) {
            if (trim(name).isEmpty()) return R.string.community_require_place_name;
            if (location == null) return R.string.community_require_location;
        }
        if (location != null && location.isPin()) {
            if (trim(name).isEmpty()) return R.string.community_require_pin_name;
            if (!location.hasValidCoordinates()) return R.string.community_require_location;
        }
        return 0;
    }
}
