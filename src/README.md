# ClimaSim - Interactive 3D Climate Visualization Platform

## Addressing SDG 13: Climate Action

ClimaSim is an interactive 3D educational tool that visualizes historical and projected climate change data on a realistic, globe-centric interface. It uses real data from NASA, NOAA, NSIDC, FAO, EM-DAT, and the Climate Action Tracker.

---

## About The Project

This project provides an engaging way to explore climate change. Users can see the impact of climate issues over time on a dynamic 3D model of Earth, navigate a timeline from 1980 to 2100, select major climate issues, explore machine learning predictions, and take action through climate solutions.

### Key Features

- Realistic 3D Earth with high-resolution textures, day/night cycles, clouds, and atmospheric scattering
- Interactive timeline with year slider from 1980 to 2100
- Temperature heat map particles showing global warming patterns
- ML-powered future predictions using 5-model ensemble (Transformer, LSTM, GRU, XGBoost, Physics-Informed NN)
- Kessler Syndrome simulation for satellite collisions
- Polar ice cap visualization with real NSIDC satellite imagery
- Country emissions particles from Climate Action Tracker data
- Sector benchmarks for Paris-aligned 1.5C targets
- Three view modes: Global, Continental, and Local location views
- Celestial objects including Sun, Moon, and planets with accurate orbits
- Solutions explorer with 100+ real climate solutions from Project Drawdown
- Voice narration for climate data explanation
- 95 percent confidence intervals for ML predictions
- Tipping point detection for ice-free summer events

### Built With

- Java JDK 17
- Maven for dependency management
- LWJGL 3 for OpenGL 3D rendering
- Dear ImGui for user interface
- JOML for 3D mathematics
- Jackson and Gson for JSON processing
- Flask Python server for ML predictions
- TensorFlow/Keras for ensemble ML models

---

## Data Sources - 100 Percent Real

| Data Type | Source | Years |
|-----------|--------|-------|
| Temperature | NASA GISTEMP | 1880-2024 |
| CO2 Concentration | NOAA Mauna Loa | 1958-2024 |
| Arctic Ice | NSIDC | 1979-2025 |
| Sea Level | NASA/JPL | 1993-2025 |
| Forest Cover | FAO | 1990-2025 |
| Extreme Weather | EM-DAT | 1900-2025 |
| Country Emissions | Climate Action Tracker | 1990-2035 |
| Sector Benchmarks | Climate Action Tracker | 2020-2035 |
| Future Projections | IPCC AR6 CMIP6 models | 2025-2100 |

---

## Getting Started

### Prerequisites

- Java Development Kit (JDK) 17 or newer
- Apache Maven 3.6 or newer
- Python 3.8 or newer (for ML server)
- OpenGL 3.3 compatible graphics card

### Installation and Running

Clone the repository:

The standalone JAR will be in `target/climasim-project-1.0.0-shaded.jar`

---

## Controls

- Left Click and Drag: Rotate Earth
- Right Click and Drag: Pan camera
- Mouse Wheel: Zoom in and out
- W and S: Zoom
- Q and E: Roll camera
- R: Reset camera view
- Arrow Keys: Rotate view
- N: View North Pole
- M: View South Pole
- L: Toggle Data Layers Panel
- F: Toggle camera mode (Orbit and Fly)

---

## Project Structure

---

## Application Flow

1. Welcome Screen: Introduction to ClimaSim
2. Main View: 3D globe with year slider
3. Climate Issues: Select from Global Warming, Deforestation, Sea Level Rise, Ocean Acidification, Extreme Weather, Arctic Ice
4. ThreeViewPanel: Shows location data with Global, Continental, Local modes
5. Timeline Simulation: Year control with play and pause
6. ML Predictions: Future projections with confidence intervals
7. Solutions Panel: Real climate solutions from Project Drawdown
8. Polar Ice: North and South pole visualization
9. Space View: Solar system with planets and black hole journey

---

## ML Prediction System

The application uses a 5-model ensemble for future climate predictions:

- Transformer with attention mechanism
- LSTM for sequential memory
- GRU for efficient recurrent processing
- XGBoost for gradient boosting
- Physics-Informed Neural Network with thermodynamic constraints

Predictions include 95 percent confidence intervals and tipping point detection for ice-free summer events.

---

## Usage Guide

### Navigation
- Use left click and drag to rotate the globe
- Use scroll wheel to zoom in and out
- Press N to view the North Pole ice cap
- Press M to view the South Pole ice cap

### Timeline
- Use the year slider to change time from 1980 to 2100
- Years 1980-2024 show real historical data
- Years 2025-2100 show ML predictions
- Click Play to animate through years

### Climate Issues
- Click Global Warming to see temperature heat map particles
- Colors indicate warming severity: red for high, blue for cooling
- Particle size indicates anomaly magnitude

### Three View Panel
- Global mode: shows all data locations worldwide
- Continental mode: filter by continent
- Local mode: click a location to fly there and see detailed data

### Solutions
- Browse climate solutions categorized by type
- Each solution shows GHG reduction potential and cost
- Click Donate to support specific solutions

---

The standalone JAR will be in `target/climasim-project-1.0.0-shaded.jar`

---

## Controls

- Left Click and Drag: Rotate Earth
- Right Click and Drag: Pan camera
- Mouse Wheel: Zoom in and out
- W and S: Zoom
- Q and E: Roll camera
- R: Reset camera view
- Arrow Keys: Rotate view
- N: View North Pole
- M: View South Pole
- L: Toggle Data Layers Panel
- F: Toggle camera mode (Orbit and Fly)

---

## Project Structure


## License

Distributed under the MIT License.

---

## Acknowledgments

- NASA for GISTEMP temperature data
- NOAA for Mauna Loa CO2 data
- NSIDC for Arctic and Antarctic sea ice data
- FAO for Global Forest Resources Assessment
- EM-DAT for International Disaster Database
- Climate Action Tracker for country emissions data
- Project Drawdown for climate solutions data
- IPCC for AR6 CMIP6 model projections

---

ClimaSim - Making climate data accessible, interactive, and actionable through 3D visualization.