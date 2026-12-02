package com.itismob.s02.group5.animomap.ui.community;

import com.itismob.s02.group5.animomap.R;
import com.itismob.s02.group5.animomap.ui.map.MapPlace;

import org.junit.Test;

import static org.junit.Assert.assertEquals;

public class CommunityDraftTest {
    @Test
    public void requiresCategoryAndNonBlankContent() {
        assertEquals(R.string.community_require_category,
                CommunityDraft.validate(null, "Campus news", "", null));
        assertEquals(R.string.community_require_description, CommunityDraft.validate(
                CommunityPostType.CAMPUS_UPDATES, " \u00a0 ", "", null));
        assertEquals("Campus news", CommunityDraft.trim(" \u00a0Campus news\t"));
    }

    @Test
    public void recommendationRequiresANameAndLocation() {
        assertEquals(R.string.community_require_place_name, CommunityDraft.validate(
                CommunityPostType.POI_RECOMMENDATION, "Two tables", "", null));
        assertEquals(R.string.community_require_location, CommunityDraft.validate(
                CommunityPostType.POI_RECOMMENDATION, "Two tables", "Study nook", null));
        PostLocation place = PostLocation.fromPlace(new MapPlace("henry_sy", "Henry Sy Sr. Hall",
                "Henry Sy", "", MapPlace.Category.BUILDING, 14.56, 120.99, true));
        assertEquals(0, CommunityDraft.validate(CommunityPostType.POI_RECOMMENDATION,
                "Two tables", "Study nook", place));
    }

    @Test
    public void generalPostCanOmitLocationButMustNameAnAttachedPin() {
        assertEquals(0, CommunityDraft.validate(CommunityPostType.GENERAL_DISCUSSION,
                "Campus question", "", null));
        // A stored label without coordinates cannot be submitted as a new pin.
        PostLocation pin = PostLocation.fromStored(null, null, "Campus pin", null, null, null);
        assertEquals(R.string.community_require_pin_name, CommunityDraft.validate(
                CommunityPostType.GENERAL_DISCUSSION, "Campus question", "", pin));
        assertEquals(R.string.community_require_location, CommunityDraft.validate(
                CommunityPostType.GENERAL_DISCUSSION, "Campus question", "Study nook", pin));
    }
}
