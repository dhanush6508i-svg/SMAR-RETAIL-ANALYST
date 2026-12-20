from fastapi import FastAPI
from fastapi.middleware.cors import CORSMiddleware

from .forecaster import generate_forecast
from .schemas import ForecastRequest, ForecastResponse

app = FastAPI(
    title="Retail Demand Forecasting ML Service",
    version="1.0.0",
    description="Scikit-learn Random Forest & Baseline Demand Forecasting microservice",
)

app.add_middleware(
    CORSMiddleware,
    allow_origins=["*"],
    allow_credentials=False,
    allow_methods=["GET", "POST", "OPTIONS"],
    allow_headers=["*"],
)


@app.get("/health")
def health_check():
    return {"status": "UP", "service": "retail-ml-service"}


@app.post("/api/forecast", response_model=ForecastResponse)
def forecast_product(request: ForecastRequest):
    return generate_forecast(request)
