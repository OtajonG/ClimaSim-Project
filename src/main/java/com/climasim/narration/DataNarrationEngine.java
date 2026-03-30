package com.climasim.narration;

import com.climasim.data.models.PolarIceData;

/**
 * Generates dynamic narration text from real-time climate data
 */
public class DataNarrationEngine {
    
    private PolarIceData polarIceData;
    
    public DataNarrationEngine(PolarIceData iceData) {
        this.polarIceData = iceData;
    }
   
    public String generatePolarIceNarration(int year, boolean isNorth) {
        StringBuilder narration = new StringBuilder();
        
        String pole = isNorth ? "Arctic" : "Antarctic";
        String region = isNorth ? PolarIceData.NORTH : PolarIceData.SOUTH;
        
        float extent = polarIceData.getSeptemberExtent(year, region);
        float baseline = isNorth ? polarIceData.getBaselineNorth() : polarIceData.getBaselineSouth();
        float meltPercent = polarIceData.getMeltFraction(year, region) * 100f;
        float lostArea = baseline - extent;
        
        narration.append("The year is ").append(year).append(". ");
        
        if (year == 1979) {
            narration.append("This is where our story begins. ");
            narration.append("The ").append(pole).append(" ice cap extends ");
            narration.append(String.format("%.1f", extent)).append(" million square kilometers. ");
        } else {
            narration.append("Ice extent: ").append(String.format("%.1f", extent));
            narration.append(" million square kilometers. ");
            narration.append("Since 1979, we've lost ");
            narration.append(String.format("%.1f", lostArea));
            narration.append(" million square kilometers. ");
            
            if (meltPercent > 40) {
                narration.append("This is crisis territory. ");
                narration.append("The Arctic as we knew it is disappearing. ");
            } else if (meltPercent > 25) {
                narration.append("The melting is accelerating. ");
                narration.append("Coastal cities face rising seas. ");
            }
        }
        
        return narration.toString();
    }
}