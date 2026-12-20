from typing import List, Optional
from pydantic import BaseModel, Field


class HistoricalSalePoint(BaseModel):
    date: str = Field(..., description="ISO date YYYY-MM-DD")
    quantity: float = Field(..., ge=0)


class ForecastRequest(BaseModel):
    product_id: int
    product_name: str
    sku: str
    current_stock: int = Field(..., ge=0)
    reorder_level: int = Field(..., ge=0)
    forecast_days: int = Field(default=14, ge=1, le=90)
    history: List[HistoricalSalePoint]


class ForecastPoint(BaseModel):
    date: str
    predicted_quantity: float


class EvaluationMetrics(BaseModel):
    mae: Optional[float] = None
    rmse: Optional[float] = None
    mape: Optional[float] = None
    test_days: int = 0
    note: str


class InventoryRecommendation(BaseModel):
    total_predicted_demand: float
    current_stock: int
    reorder_level: int
    needs_restock: bool
    recommended_reorder_quantity: int
    estimated_days_until_stockout: Optional[int] = None
    status: str
    message: str


class ForecastResponse(BaseModel):
    product_id: int
    product_name: str
    sku: str
    forecast_days: int
    method_used: str
    data_sufficiency: str
    historical_days_count: int
    warning: Optional[str] = None
    historical_series: List[HistoricalSalePoint]
    forecast_series: List[ForecastPoint]
    metrics: EvaluationMetrics
    recommendation: InventoryRecommendation
