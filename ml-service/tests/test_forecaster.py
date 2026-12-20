from datetime import date, timedelta
from app.forecaster import generate_forecast
from app.schemas import ForecastRequest, HistoricalSalePoint


def test_empty_history_returns_insufficient_data():
    req = ForecastRequest(
        product_id=1,
        product_name="Test Rice 5kg",
        sku="SKU-001",
        current_stock=20,
        reorder_level=10,
        forecast_days=7,
        history=[],
    )
    res = generate_forecast(req)
    assert res.method_used == "INSUFFICIENT_DATA"
    assert res.forecast_series == []
    assert res.warning is not None


def test_short_history_uses_baseline():
    start = date(2026, 1, 1)
    history = [
        HistoricalSalePoint(date=(start + timedelta(days=i)).isoformat(), quantity=5.0)
        for i in range(6)
    ]
    req = ForecastRequest(
        product_id=2,
        product_name="Green Tea Box",
        sku="SKU-002",
        current_stock=15,
        reorder_level=10,
        forecast_days=7,
        history=history,
    )
    res = generate_forecast(req)
    assert res.method_used == "SIMPLE_MOVING_AVERAGE_BASELINE"
    assert len(res.forecast_series) == 7
    assert res.recommendation.needs_restock is True


def test_long_history_uses_random_forest_with_metrics():
    start = date(2026, 1, 1)
    history = [
        HistoricalSalePoint(
            date=(start + timedelta(days=i)).isoformat(),
            quantity=float(10 + (i % 7) * 2),
        )
        for i in range(35)
    ]
    req = ForecastRequest(
        product_id=3,
        product_name="Wireless Mouse",
        sku="SKU-003",
        current_stock=40,
        reorder_level=20,
        forecast_days=14,
        history=history,
    )
    res = generate_forecast(req)
    assert res.method_used == "RANDOM_FOREST_REGRESSOR"
    assert len(res.forecast_series) == 14
    assert res.metrics.mae is not None
    assert res.metrics.rmse is not None
    assert res.metrics.test_days > 0
