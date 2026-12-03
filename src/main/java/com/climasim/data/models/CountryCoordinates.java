package com.climasim.data.models;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.util.HashMap;
import java.util.Map;

/**
 * Loads real country centroid coordinates from countries.csv
 * Maps ISO3 country codes to lat/lon
 */
public class CountryCoordinates {

    private static CountryCoordinates instance;
    private final Map<String, float[]> iso2ToCoords = new HashMap<>();
    private final Map<String, String>  iso3ToIso2   = new HashMap<>();

    private static final String CSV_PATH = "/data/country_coordinates/countries.csv";
    private final Map<String, String> iso2ToName = new HashMap<>();
    private CountryCoordinates() {
        loadCSV();
        buildIso3Map();
    }

    public static CountryCoordinates getInstance() {
        if (instance == null) instance = new CountryCoordinates();
        return instance;
    }

    private void loadCSV() {
        try {
            InputStream is = getClass().getResourceAsStream(CSV_PATH);
            if (is == null) {
                System.err.println("CountryCoordinates: file not found: " + CSV_PATH);
                return;
            }
            BufferedReader reader = new BufferedReader(new InputStreamReader(is));
            String line = reader.readLine(); // skip header

            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.isEmpty()) continue;

                // Format: country(iso2),latitude,longitude,name
                // Name may be quoted with commas inside — parse carefully
                int firstComma  = line.indexOf(',');
                if (firstComma < 0) continue;
                int secondComma = line.indexOf(',', firstComma + 1);
                if (secondComma < 0) continue;
                int thirdComma  = line.indexOf(',', secondComma + 1);
                if (thirdComma < 0) continue;

                String iso2   = line.substring(0, firstComma).trim().toUpperCase();
                String latStr = line.substring(firstComma + 1, secondComma).trim();
                String lonStr = line.substring(secondComma + 1, thirdComma).trim();
                String name   = line.substring(thirdComma + 1).trim().replace("\"", "");

                iso2ToName.put(iso2, name);
                try {
                    float lat = Float.parseFloat(latStr);
                    float lon = Float.parseFloat(lonStr);
                    iso2ToCoords.put(iso2, new float[]{lat, lon});
                    if (iso2ToCoords.size() < 5) { // print the first few rows as they load
                        System.out.printf("[COORD-CHECK] %s → lat=%.4f lon=%.4f%n", iso2, lat, lon);
                    }
                } catch (NumberFormatException ignored) {}
            }
            reader.close();
            System.out.println("CountryCoordinates: loaded " + iso2ToCoords.size() + " countries");

        } catch (Exception e) {
            System.err.println("CountryCoordinates load error: " + e.getMessage());
        }
    }

    /**
     * ISO3 → ISO2 mapping built from real UN standard codes
     * Source: ISO 3166-1
     */
    private void buildIso3Map() {
        // Only real UN ISO 3166-1 mappings — no invented data
        String[][] mappings = {
            {"AFG","AF"},{"ALB","AL"},{"DZA","DZ"},{"AND","AD"},{"AGO","AO"},
            {"ATG","AG"},{"ARG","AR"},{"ARM","AM"},{"AUS","AU"},{"AUT","AT"},
            {"AZE","AZ"},{"BHS","BS"},{"BHR","BH"},{"BGD","BD"},{"BRB","BB"},
            {"BLR","BY"},{"BEL","BE"},{"BLZ","BZ"},{"BEN","BJ"},{"BTN","BT"},
            {"BOL","BO"},{"BIH","BA"},{"BWA","BW"},{"BRA","BR"},{"BRN","BN"},
            {"BGR","BG"},{"BFA","BF"},{"BDI","BI"},{"CPV","CV"},{"KHM","KH"},
            {"CMR","CM"},{"CAN","CA"},{"CAF","CF"},{"TCD","TD"},{"CHL","CL"},
            {"CHN","CN"},{"COL","CO"},{"COM","KM"},{"COD","CD"},{"COG","CG"},
            {"CRI","CR"},{"CIV","CI"},{"HRV","HR"},{"CUB","CU"},{"CYP","CY"},
            {"CZE","CZ"},{"DNK","DK"},{"DJI","DJ"},{"DOM","DO"},{"ECU","EC"},
            {"EGY","EG"},{"SLV","SV"},{"GNQ","GQ"},{"ERI","ER"},{"EST","EE"},
            {"SWZ","SZ"},{"ETH","ET"},{"FJI","FJ"},{"FIN","FI"},{"FRA","FR"},
            {"GAB","GA"},{"GMB","GM"},{"GEO","GE"},{"DEU","DE"},{"GHA","GH"},
            {"GRC","GR"},{"GRD","GD"},{"GTM","GT"},{"GIN","GN"},{"GNB","GW"},
            {"GUY","GY"},{"HTI","HT"},{"HND","HN"},{"HUN","HU"},{"ISL","IS"},
            {"IND","IN"},{"IDN","ID"},{"IRN","IR"},{"IRQ","IQ"},{"IRL","IE"},
            {"ISR","IL"},{"ITA","IT"},{"JAM","JM"},{"JPN","JP"},{"JOR","JO"},
            {"KAZ","KZ"},{"KEN","KE"},{"PRK","KP"},{"KOR","KR"},{"KWT","KW"},
            {"KGZ","KG"},{"LAO","LA"},{"LVA","LV"},{"LBN","LB"},{"LSO","LS"},
            {"LBR","LR"},{"LBY","LY"},{"LIE","LI"},{"LTU","LT"},{"LUX","LU"},
            {"MDG","MG"},{"MWI","MW"},{"MYS","MY"},{"MDV","MV"},{"MLI","ML"},
            {"MLT","MT"},{"MRT","MR"},{"MUS","MU"},{"MEX","MX"},{"MDA","MD"},
            {"MCO","MC"},{"MNG","MN"},{"MNE","ME"},{"MAR","MA"},{"MOZ","MZ"},
            {"MMR","MM"},{"NAM","NA"},{"NPL","NP"},{"NLD","NL"},{"NZL","NZ"},
            {"NIC","NI"},{"NER","NE"},{"NGA","NG"},{"MKD","MK"},{"NOR","NO"},
            {"OMN","OM"},{"PAK","PK"},{"PAN","PA"},{"PNG","PG"},{"PRY","PY"},
            {"PER","PE"},{"PHL","PH"},{"POL","PL"},{"PRT","PT"},{"QAT","QA"},
            {"ROU","RO"},{"RUS","RU"},{"RWA","RW"},{"SAU","SA"},{"SEN","SN"},
            {"SRB","RS"},{"SLE","SL"},{"SGP","SG"},{"SVK","SK"},{"SVN","SI"},
            {"SOM","SO"},{"ZAF","ZA"},{"ESP","ES"},{"LKA","LK"},{"SDN","SD"},
            {"SUR","SR"},{"SWE","SE"},{"CHE","CH"},{"SYR","SY"},{"TWN","TW"},
            {"TJK","TJ"},{"TZA","TZ"},{"THA","TH"},{"TLS","TL"},{"TGO","TG"},
            {"TTO","TT"},{"TUN","TN"},{"TUR","TR"},{"TKM","TM"},{"UGA","UG"},
            {"UKR","UA"},{"ARE","AE"},{"GBR","GB"},{"USA","US"},{"URY","UY"},
            {"UZB","UZ"},{"VEN","VE"},{"VNM","VN"},{"YEM","YE"},{"ZMB","ZM"},
            {"ZWE","ZW"},{"SSD","SS"},{"XKX","XK"}
        };
        for (String[] m : mappings) iso3ToIso2.put(m[0], m[1]);
    }

    /**
     * Get real coordinates for an ISO3 country code.
     * Returns null if not found — caller must handle this.
     */
    public float[] getCoords(String iso3) {
        if (iso3 == null || iso3.isEmpty()) return null;
        String iso2 = iso3ToIso2.get(iso3.toUpperCase());
        if (iso2 == null) return null;
        return iso2ToCoords.get(iso2);
    }
    public String getCountryFullName(String iso3) {
        if (iso3 == null) return null;
        String iso2 = iso3ToIso2.get(iso3.toUpperCase());
        if (iso2 == null) return null;
        return iso2ToName.get(iso2);
    }
    public Map<String, float[]> getAllIso3Coords() {
        Map<String, float[]> result = new HashMap<>();
        for (Map.Entry<String, String> e : iso3ToIso2.entrySet()) {
            float[] coords = iso2ToCoords.get(e.getValue());
            if (coords != null) result.put(e.getKey(), coords);
        }
        return result;
    }

    /**
     * Nearest known country centroid to the given lat/lon — a rough
     * approximation, used only when a particle isn't already tagged with an
     * exact country (e.g. a city/region particle like "Tokyo" or
     * "Arctic Alaska" rather than a "Country Emissions" particle that
     * already carries its real country name).
     */
    public String findNearestCountry(float lat, float lon) {
        String best = null;
        double bestDist = Double.MAX_VALUE;
        for (Map.Entry<String, float[]> e : getAllIso3Coords().entrySet()) {
            float[] c = e.getValue();
            double dist = Math.hypot(c[0] - lat, c[1] - lon);
            if (dist < bestDist) { bestDist = dist; best = e.getKey(); }
        }
        return best;
    }
}