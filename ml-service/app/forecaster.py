from __future__ import annotations

import math
from typing import List, Tuple, Optional

import numpy as np
import pandas as pd
from sklearn.ensemble import RandomForestRegressor
from sklearn.metrics import mean_absolute_error, root_mean_squared_error

from .schemas import (
    EvaluationMetrics,
    ForecastPoint,
    ForecastRequest,
    ForecastResponse,
    HistoricalSalePoint,
    InventoryRecommendation,
)

MIN_DAYS_FOR_ML = 14
MIN_DAYS_FOR_EVAL = 21


def _build_daily_series(history: List[HistoricalSalePoint]) -> pd.DataFrame:
    if not history:
        return pd.DataFrame(columns=["date", "quantity"])

    df = pd.DataFrame([{"date": p.date, "quantity": float(p.quantity)} for p in history])
    df["date"] = pd.to_datetime(df["date"])
    daily = df.groupby("date", as_index=False)["quantity"].sum().sort_values("date")

    # Fill missing calendar days between first and last sale with 0 demand
    full_range = pd.date_range(start=daily["date"].min(), end=daily["date"].max(), freq="D")
    daily = daily.set_index("date").reindex(full_range, fill_value=0.0).rename_axis("date").reset_index()
    return daily


def _create_features(series_df: pd.DataFrame) -> pd.DataFrame:
    df = series_df.copy()
    df["day_of_week"] = df["date"].dt.dayofweek
    df["day_of_month"] = df["date"].dt.day
    df["month"] = df["date"].dt.month
    df["is_weekend"] = (df["day_of_week"] >= 5).astype(int)
    df["lag_1"] = df["quantity"].shift(1)
    df["lag_7"] = df["quantity"].shift(7)
    df["rolling_mean_7"] = df["quantity"].shift(1).rolling(window=7, min_periods=1).mean()
    df["rolling_mean_14"] = df["quantity"].shift(1).rolling(window=14, min_periods=1).mean()
    df["trend_index"] = np.arange(len(df))
    return df


FEATURE_COLS = [
    "day_of_week",
    "day_of_month",
    "month",
    "is_weekend",
    "lag_1",
    "lag_7",
    "rolling_mean_7",
    "rolling_mean_14",
    "trend_index",
]


def _safe_mape(y_true: np.ndarray, y_pred: np.ndarray) -> Optional[float]:
    non_zero_mask = y_true > 0
    if not np.any(non_zero_mask):
        return None
    mape_val = np.mean(np.abs((y_true[non_zero_mask] - y_pred[non_zero_mask]) / y_true[non_zero_mask])) * 100.0
    return round(float(mape_val), 2)


def _train_and_forecast_rf(
    daily: pd.DataFrame, forecast_days: int
) -> Tuple[List[ForecastPoint], EvaluationMetrics]:
    feat_df = _create_features(daily).dropna().reset_index(drop=True)

    # Evaluate on holdout split if enough rows exist
    metrics = EvaluationMetrics(
        mae=None,
        rmse=None,
        mape=None,
        test_days=0,
        note="Insufficient historical window for holdout evaluation (requires at least 21 days).",
    )

    if len(daily) >= MIN_DAYS_FOR_EVAL and len(feat_df) >= 12:
        test_size = min(7, max(4, len(feat_df) // 4))
        train_df = feat_df.iloc[:-test_size]
        test_df = feat_df.iloc[-test_size:]

        eval_model = RandomForestRegressor(
            n_estimators=120, max_depth=8, min_samples_leaf=2, random_state=42
        )
        eval_model.fit(train_df[FEATURE_COLS], train_df["quantity"])
        preds = np.clip(eval_model.predict(test_df[FEATURE_COLS]), 0, None)
        y_true = test_df["quantity"].to_numpy()

        mae = round(float(mean_absolute_error(y_true, preds)), 2)
        rmse = round(float(root_mean_squared_error(y_true, preds)), 2)
        mape = _safe_mape(y_true, preds)
        metrics = EvaluationMetrics(
            mae=mae,
            rmse=rmse,
            mape=mape,
            test_days=int(test_size),
            note=f"Evaluated on the most recent {test_size} days holdout split.",
        )

    # Fit final model on all available feature rows
    model = RandomForestRegressor(
        n_estimators=150, max_depth=8, min_samples_leaf=2, random_state=42
    )
    model.fit(feat_df[FEATURE_COLS], feat_df["quantity"])

    # Recursive multi-step forecast
    working = daily.copy()
    forecast_points: List[ForecastPoint] = []
    last_date = working["date"].max()

    for step in range(1, forecast_days + 1):
        next_date = last_date + pd.Timedelta(days=step)
        trend_idx = len(working)
        recent_vals = working["quantity"].to_numpy()

        lag_1 = float(recent_vals[-1]) if len(recent_vals) >= 1 else 0.0
        lag_7 = float(recent_vals[-7]) if len(recent_vals) >= 7 else float(np.mean(recent_vals))
        roll_7 = float(np.mean(recent_vals[-7:]))
        roll_14 = float(np.mean(recent_vals[-14:]))

        row = pd.DataFrame(
            [
                {
                    "day_of_week": next_date.dayofweek,
                    "day_of_month": next_date.day,
                    "month": next_date.month,
                    "is_weekend": 1 if next_date.dayofweek >= 5 else 0,
                    "lag_1": lag_1,
                    "lag_7": lag_7,
                    "rolling_mean_7": roll_7,
                    "rolling_mean_14": roll_14,
                    "trend_index": trend_idx,
                }
            ]
        )

        pred = max(0.0, float(model.predict(row[FEATURE_COLS])[0]))
        pred_rounded = round(pred, 2)
        forecast_points.append(
            ForecastPoint(date=next_date.strftime("%Y-%m-%d"), predicted_quantity=pred_rounded)
        )
        working = pd.concat(
            [working, pd.DataFrame([{"date": next_date, "quantity": pred_rounded}])],
            ignore_index=True,
        )

    return forecast_points, metrics


def _baseline_forecast(
    daily: pd.DataFrame, forecast_days: int
) -> Tuple[List[ForecastPoint], EvaluationMetrics]:
    if daily.empty:
        return [], EvaluationMetrics(
            mae=None,
            rmse=None,
            mape=None,
            test_days=0,
            note="No historical sales data available.",
        )

    window = daily["quantity"].tail(min(7, len(daily)))
    avg_daily = round(float(window.mean()), 2)
    last_date = daily["date"].max()

    forecast_points = [
        ForecastPoint(
            date=(last_date + pd.Timedelta(days=step)).strftime("%Y-%m-%d"),
            predicted_quantity=avg_daily,
        )
        for step in range(1, forecast_days + 1)
    ]

    metrics = EvaluationMetrics(
        mae=None,
        rmse=None,
        mape=None,
        test_days=0,
        note="Baseline moving average used due to limited historical data (< 14 days).",
    )
    return forecast_points, metrics


def _build_recommendation(
    forecast_points: List[ForecastPoint], current_stock: int, reorder_level: int
) -> InventoryRecommendation:
    total_demand = round(sum(p.predicted_quantity for p in forecast_points), 2)

    cumulative = 0.0
    stockout_day: Optional[int] = None
    for idx, pt in enumerate(forecast_points, start=1):
        cumulative += pt.predicted_quantity
        if current_stock <= cumulative and stockout_day is None:
            stockout_day = idx

    projected_ending_stock = current_stock - total_demand
    needs_restock = projected_ending_stock <= reorder_level or current_stock <= reorder_level

    if needs_restock:
        target_stock = total_demand + reorder_level
        reorder_qty = max(0, int(math.ceil(target_stock - current_stock)))
    else:
        reorder_qty = 0

    if current_stock == 0:
        status = "OUT_OF_STOCK"
        message = f"Product is out of stock. Order at least {reorder_qty} units immediately."
    elif stockout_day is not None:
        status = "CRITICAL"
        message = (
            f"Stock is projected to run out in {stockout_day} day(s). "
            f"Recommended reorder quantity: {reorder_qty} units."
        )
    elif needs_restock:
        status = "RESTOCK_SOON"
        message = (
            f"Projected ending stock will fall below reorder level ({reorder_level}). "
            f"Recommended reorder quantity: {reorder_qty} units."
        )
    else:
        status = "HEALTHY"
        message = "Current inventory is sufficient to cover forecasted demand with safety stock."

    return InventoryRecommendation(
        total_predicted_demand=total_demand,
        current_stock=current_stock,
        reorder_level=reorder_level,
        needs_restock=needs_restock,
        recommended_reorder_quantity=reorder_qty,
        estimated_days_until_stockout=stockout_day,
        status=status,
        message=message,
    )


def generate_forecast(req: ForecastRequest) -> ForecastResponse:
    daily = _build_daily_series(req.history)
    hist_days = len(daily)

    if hist_days == 0:
        return ForecastResponse(
            product_id=req.product_id,
            product_name=req.product_name,
            sku=req.sku,
            forecast_days=req.forecast_days,
            method_used="INSUFFICIENT_DATA",
            data_sufficiency="NONE",
            historical_days_count=0,
            warning="No historical sales found for this product. Record sales or upload a sales dataset to enable forecasting.",
            historical_series=[],
            forecast_series=[],
            metrics=EvaluationMetrics(
                mae=None,
                rmse=None,
                mape=None,
                test_days=0,
                note="Cannot compute metrics without historical sales data.",
            ),
            recommendation=_build_recommendation([], req.current_stock, req.reorder_level),
        )

    historical_series = [
        HistoricalSalePoint(date=row["date"].strftime("%Y-%m-%d"), quantity=round(float(row["quantity"]), 2))
        for _, row in daily.iterrows()
    ]

    if hist_days < MIN_DAYS_FOR_ML:
        forecast_points, metrics = _baseline_forecast(daily, req.forecast_days)
        method_used = "SIMPLE_MOVING_AVERAGE_BASELINE"
        sufficiency = "LIMITED"
        warning = (
            f"Only {hist_days} day(s) of historical span available. "
            f"Using a simple moving average baseline instead of Random Forest (requires >= {MIN_DAYS_FOR_ML} days)."
        )
    else:
        forecast_points, metrics = _train_and_forecast_rf(daily, req.forecast_days)
        method_used = "RANDOM_FOREST_REGRESSOR"
        sufficiency = "SUFFICIENT" if hist_days >= MIN_DAYS_FOR_EVAL else "MODERATE"
        warning = (
            None
            if hist_days >= MIN_DAYS_FOR_EVAL
            else f"Model trained on {hist_days} days. Upload >= {MIN_DAYS_FOR_EVAL} days of history to unlock holdout MAE/RMSE/MAPE metrics."
        )

    recommendation = _build_recommendation(
        forecast_points, req.current_stock, req.reorder_level
    )

    return ForecastResponse(
        product_id=req.product_id,
        product_name=req.product_name,
        sku=req.sku,
        forecast_days=req.forecast_days,
        method_used=method_used,
        data_sufficiency=sufficiency,
        historical_days_count=hist_days,
        warning=warning,
        historical_series=historical_series,
        forecast_series=forecast_points,
        metrics=metrics,
        recommendation=recommendation,
    )
