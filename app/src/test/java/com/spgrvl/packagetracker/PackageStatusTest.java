package com.spgrvl.packagetracker;

import static org.junit.Assert.assertEquals;

import org.junit.BeforeClass;
import org.junit.Test;

import java.util.Map;

public class PackageStatusTest {
    private static String[] problem;
    private static String[] delivered;
    private static String[] notDelivered;
    private static String[] outForDelivery;

    @BeforeClass
    public static void loadKeywords() {
        StringResources strings = StringResources.load("values");
        problem = strings.array("status_keywords_problem");
        delivered = strings.array("status_keywords_delivered");
        notDelivered = strings.array("status_keywords_not_delivered");
        outForDelivery = strings.array("status_keywords_out_for_delivery");
    }

    private static PackageStatus active(String statusText) {
        return PackageStatus.classify(false, statusText, problem, delivered, notDelivered, outForDelivery);
    }

    private static PackageStatus completed(String statusText) {
        return PackageStatus.classify(true, statusText, problem, delivered, notDelivered, outForDelivery);
    }

    @Test
    public void deliveredStatuses() {
        assertEquals(PackageStatus.DELIVERED, active("Παραδόθηκε"));
        assertEquals(PackageStatus.DELIVERED, active("ΠΑΡΑΔΟΘΗΚΕ"));
        assertEquals(PackageStatus.DELIVERED, active("ΠΑΡΑΔΟΣΗ - ΠΑΤΡΑ"));
        assertEquals(PackageStatus.DELIVERED, active("Delivered"));
        assertEquals(PackageStatus.DELIVERED, active("ΠΑΡΑΔΟΜΕΝΟ"));
        assertEquals(PackageStatus.DELIVERED, active("Η παραγγελία σας ολοκληρώθηκε. Ευχαριστούμε για την προτίμηση."));
        assertEquals(PackageStatus.DELIVERED, active("Your order has been completed. Thank you for choosing us."));
    }

    @Test
    public void outForDeliveryStatuses() {
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Η αποστολή βρίσκεται σε δρομολόγιο παράδοσης"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("ΠΡΟΣ ΠΑΡΑΔΟΣΗ"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Έξοδος για παράδοση"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Το δέμα σας βρίσκεται στην θυρίδα"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Το δέμα έφτασε στο Clever Point"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Arrived at the Clever Point"));
    }

    @Test
    public void skroutzPointStatuses() {
        // Waiting in the locker for the customer, delivered only once they collect it
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Παράδοση σε Skroutz Point"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Shipment arrived at locker"));
        assertEquals(PackageStatus.DELIVERED, active("Παραδόθηκε"));
        assertEquals(PackageStatus.DELIVERED, active("Shipment was delivered"));
    }

    @Test
    public void issueStatuses() {
        assertEquals(PackageStatus.ISSUE, active("Δεν καταφέραμε να παραλάβουμε το δέμα από το κατάστημα"));
        assertEquals(PackageStatus.ISSUE, active("Το δέμα έχει επιστραφεί"));
        assertEquals(PackageStatus.ISSUE, active("ΠΑΡΑΔΟΣΗ ΣΤΟΝ ΑΠΟΣΤΟΛΕΑ"));
        assertEquals(PackageStatus.ISSUE, active("Cancelled"));
    }

    @Test
    public void problemKeywordsWinOverDelivered() {
        assertEquals(PackageStatus.ISSUE, active("Parcel not delivered"));
        assertEquals(PackageStatus.ISSUE, active("Could not be delivered"));
    }

    @Test
    public void stillOnItsWayDespiteMentioningDelivery() {
        assertEquals(PackageStatus.IN_TRANSIT, active("Being delivered"));
        assertEquals(PackageStatus.IN_TRANSIT, active("To be delivered by E-shop to BOX NOW"));
    }

    @Test
    public void pendingAndInTransitStatuses() {
        assertEquals(PackageStatus.PENDING, active(null));
        assertEquals(PackageStatus.PENDING, active(""));
        assertEquals(PackageStatus.PENDING, active("Status: None"));
        assertEquals(PackageStatus.IN_TRANSIT, active("ΑΝΑΧΩΡΗΣΗ ΑΠΟ ΚΕΝΤΡΟ ΔΙΑΛΟΓΗΣ"));
        // Pickup from sender is normal progress, not a return
        assertEquals(PackageStatus.IN_TRANSIT, active("ΠΑΡΑΛΑΒΗ ΑΠΟ ΑΠΟΣΤΟΛΕΑ - Ρ***Κ"));
    }

    @Test
    public void completedPackagesFollowCarrierStatus() {
        assertEquals(PackageStatus.DELIVERED, completed("Παραδόθηκε"));
        assertEquals(PackageStatus.ISSUE, completed("Το δέμα έχει επιστραφεί"));
        assertEquals(PackageStatus.COMPLETED, completed("ΑΝΑΧΩΡΗΣΗ ΑΠΟ ΚΕΝΤΡΟ ΔΙΑΛΟΓΗΣ"));
        assertEquals(PackageStatus.COMPLETED, completed("Status: None"));
    }

    @Test
    public void boxNowStatusesInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            Map<String, String> boxNow = StringResources.load(valuesDir).stringsWithPrefix("boxNow_");
            for (Map.Entry<String, String> status : boxNow.entrySet()) {
                String name = status.getKey();
                PackageStatus expected;
                if (name.matches("boxNow_(canceled|cancelled.*|expired.*|lost|missing|returned)")) {
                    expected = PackageStatus.ISSUE;
                } else if (name.equals("boxNow_delivered")) {
                    expected = PackageStatus.DELIVERED;
                } else if (name.matches("boxNow_(in_)?final_destination")) {
                    expected = PackageStatus.OUT_FOR_DELIVERY;
                } else {
                    expected = PackageStatus.IN_TRANSIT;
                }
                assertEquals(valuesDir + "/" + name + " \"" + status.getValue() + "\"",
                        expected, active(status.getValue()));
            }
        }
    }

    @Test
    public void bizCourierStatuses() {
        assertEquals(PackageStatus.DELIVERED, active("Αποστολή Παραδόθηκε"));
        assertEquals(PackageStatus.DELIVERED, active("Delivered"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Ανάθεση στον Οδηγό"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Assigned to Courier"));
        assertEquals(PackageStatus.IN_TRANSIT, active("Assigned to the Responsible Associate"));
        assertEquals(PackageStatus.IN_TRANSIT, active("Ανάθεση στον Συνεργάτη"));
    }

    @Test
    public void packManStatusesInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            Map<String, String> packMan = StringResources.load(valuesDir).stringsWithPrefix("packMan_");
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(packMan.get("packMan_created")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(packMan.get("packMan_driver_assigned")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(packMan.get("packMan_scheduled")));
            assertEquals(valuesDir, PackageStatus.OUT_FOR_DELIVERY, active(packMan.get("packMan_with_driver")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(packMan.get("packMan_in_transit")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(packMan.get("packMan_at_hub")));
            assertEquals(valuesDir, PackageStatus.ISSUE, active(packMan.get("packMan_failed")));
            assertEquals(valuesDir, PackageStatus.DELIVERED, active(packMan.get("packMan_delivered")));
            assertEquals(valuesDir, PackageStatus.ISSUE, active(packMan.get("packMan_returning")));
            assertEquals(valuesDir, PackageStatus.ISSUE, active(packMan.get("packMan_cancelled_absent")));
            assertEquals(valuesDir, PackageStatus.ISSUE, active(packMan.get("packMan_cancelled")));
        }
    }

    @Test
    public void ikeaStatusesInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            Map<String, String> ikea = StringResources.load(valuesDir).stringsWithPrefix("ikea_");
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(ikea.get("ikea_order_placed")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(ikea.get("ikea_ready_to_ship")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(ikea.get("ikea_order_routed")));
            // Handed to the courier, not to the customer
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(ikea.get("ikea_handed_to_box_now")));
            assertEquals(valuesDir, PackageStatus.OUT_FOR_DELIVERY, active(ikea.get("ikea_at_store")));
            assertEquals(valuesDir, PackageStatus.DELIVERED, active(ikea.get("ikea_delivery_completed")));
            assertEquals(valuesDir, PackageStatus.DELIVERED, active(ikea.get("ikea_order_completed")));
        }
    }

    @Test
    public void plaisioStatusesInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            Map<String, String> plaisio = StringResources.load(valuesDir).stringsWithPrefix("plaisio_");
            assertEquals(valuesDir, PackageStatus.DELIVERED, active(plaisio.get("plaisio_delivered")));
            assertEquals(valuesDir, PackageStatus.OUT_FOR_DELIVERY,
                    active(String.format(plaisio.get("plaisio_ready_for_pickup"), "ΚΑΤΑΣΤΗΜΑ ΠΑΤΡΑΣ - ΚΕΝΤΡΟ", "27/07/2026")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_sent_to_store"), "ΚΑΤΑΣΤΗΜΑ ΠΑΤΡΑΣ - ΚΕΝΤΡΟ")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_scheduled_delivery"), "22/10/2025")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(String.format(
                    plaisio.get("plaisio_scheduled_delivery_window"), "08/10/2026", "10:20", "12:20")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_collecting_products_estimate"), "14/10/2026")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(plaisio.get("plaisio_invoiced")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(String.format(plaisio.get("plaisio_processing_pickup"),
                    "18/12/2020", "10:00", "ΚΑΤΑΣΤΗΜΑ ΒΕΝΙΖΕΛΟΥ ΘΕΣΣΑΛΟΝΙΚ")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(String.format(plaisio.get("plaisio_invoiced_pickup"),
                    "18/12/2020", "10:00", "ΚΑΤΑΣΤΗΜΑ ΒΕΝΙΖΕΛΟΥ ΘΕΣΣΑΛΟΝΙΚ")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_invoiced_for_courier"), "BOX NOW")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_invoiced_for_agency"), "ΔΙΑΚΙΝΗΣΙΣ ΑΕ")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_picked_up_by_courier"), "BOX NOW")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT,
                    active(String.format(plaisio.get("plaisio_handed_to_courier"), "29/07")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(String.format(plaisio.get("plaisio_courier_delayed"),
                    "0000000106", "17/03/2021", "ΓΕΝΙΚΗ ΤΑΧΥΔΡΟΜΙΚΗ")));
            assertEquals(valuesDir, PackageStatus.IN_TRANSIT, active(plaisio.get("plaisio_on_hold")));
        }
    }

    @Test
    public void diakinisisStatusesInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            Map<String, String> diakinisis = StringResources.load(valuesDir).stringsWithPrefix("diakinisis_");
            for (Map.Entry<String, String> status : diakinisis.entrySet()) {
                String name = status.getKey();
                PackageStatus expected;
                if (name.equals("diakinisis_delivered")) {
                    expected = PackageStatus.DELIVERED;
                } else if (name.equals("diakinisis_out_for_delivery")) {
                    expected = PackageStatus.OUT_FOR_DELIVERY;
                } else {
                    // Including the hand-over to a local partner, which mentions delivery
                    expected = PackageStatus.IN_TRANSIT;
                }
                assertEquals(valuesDir + "/" + name, expected, active(status.getValue()));
            }
            assertEquals(valuesDir, PackageStatus.DELIVERED, active(diakinisis.get("diakinisis_delivered") + " (TEST RECIPIENT)"));
        }
    }

    @Test
    public void aiolosStatusesInBothLanguages() {
        for (String valuesDir : new String[]{"values", "values-el"}) {
            Map<String, String> aiolos = StringResources.load(valuesDir).stringsWithPrefix("aiolos_");
            assertEquals(valuesDir, PackageStatus.OUT_FOR_DELIVERY, active(aiolos.get("aiolos_out_for_delivery")));
            assertEquals(valuesDir, PackageStatus.ISSUE, active(aiolos.get("aiolos_not_delivered")));
            assertEquals(valuesDir, PackageStatus.DELIVERED, active(aiolos.get("aiolos_delivered") + " (ΣΦΡΑΓΙΔΑ)"));
        }
    }

    @Test
    public void dhlStatuses() {
        assertEquals(PackageStatus.DELIVERED, active("Delivered"));
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("Shipment is out with courier for delivery"));
        // DHL's Greek wording of the same status
        assertEquals(PackageStatus.OUT_FOR_DELIVERY, active("ΕΚΤΙΜΩΜΕΝΗ ΠΑΡΑΔΟΣΗ"));
        assertEquals(PackageStatus.ISSUE, active("Shipment is on hold"));
        assertEquals(PackageStatus.ISSUE, active("Delivery attempted; recipient not home"));
        assertEquals(PackageStatus.IN_TRANSIT, active("Shipment information received"));
        assertEquals(PackageStatus.IN_TRANSIT, active("Payment is received and recorded for shipment related fees"));
        assertEquals(PackageStatus.IN_TRANSIT, active("Arrived at DHL Sort Facility LEIPZIG - GERMANY"));
    }

    @Test
    public void normalizeIgnoresCaseAccentsAndFinalSigma() {
        assertEquals("παραδοθηκε", PackageStatus.normalize("ΠΑΡΑΔΌΘΗΚΕ"));
        assertEquals("προσ παραδοση", PackageStatus.normalize("Προς Παράδοση"));
        assertEquals("ι", PackageStatus.normalize("ΐ"));
    }
}
