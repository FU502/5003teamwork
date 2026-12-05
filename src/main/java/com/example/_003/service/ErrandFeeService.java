package com.example._003.service;

import com.example._003.config.DispatchProperties;
import com.example._003.dto.ErrandFeeRequest;
import com.example._003.dto.ErrandFeeResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

@Service
@RequiredArgsConstructor
public class ErrandFeeService {

    private final DispatchProperties props;

    /**
     * 阶梯计费：
     * 起步价覆盖 baseKm；
     * baseKm ~ 10km 按 midPricePerKm；
     * 超过 10km 按 longPricePerKm；
     * 帮买加价；夜间按比例加价。
     */
    public ErrandFeeResponse estimate(ErrandFeeRequest req) {
        if (req.getDistanceKm() < 0) {
            throw new IllegalArgumentException("距离不能为负");
        }

        BigDecimal base = props.getErrandBaseFee();
        BigDecimal distanceFee = calcDistanceFee(req.getDistanceKm());
        BigDecimal extra = BigDecimal.ZERO;

        if ("BUY".equalsIgnoreCase(req.getErrandType())) {
            extra = extra.add(props.getErrandBuyExtra());
        }

        BigDecimal subtotal = base.add(distanceFee).add(extra);
        BigDecimal nightFee = BigDecimal.ZERO;
        if (req.isNight()) {
            nightFee = subtotal.multiply(props.getNightExtraRate())
                    .setScale(2, RoundingMode.HALF_UP);
        }

        BigDecimal total = subtotal.add(nightFee).setScale(2, RoundingMode.HALF_UP);

        ErrandFeeResponse resp = new ErrandFeeResponse();
        resp.setBaseFee(base);
        resp.setDistanceFee(distanceFee);
        resp.setExtraFee(extra.add(nightFee));
        resp.setTotalFee(total);
        resp.setBreakdown(String.format(
                "起步价=%s, 距离费=%s, 类型/夜间加价=%s, 合计=%s",
                base, distanceFee, extra.add(nightFee), total));
        return resp;
    }

    private BigDecimal calcDistanceFee(double distanceKm) {
        double baseKm = props.getErrandBaseKm();
        if (distanceKm <= baseKm) {
            return BigDecimal.ZERO;
        }
        double midKm = Math.min(distanceKm, 10.0) - baseKm;
        BigDecimal fee = props.getErrandMidPricePerKm()
                .multiply(BigDecimal.valueOf(midKm));
        if (distanceKm > 10.0) {
            double longKm = distanceKm - 10.0;
            fee = fee.add(props.getErrandLongPricePerKm()
                    .multiply(BigDecimal.valueOf(longKm)));
        }
        return fee.setScale(2, RoundingMode.HALF_UP);
    }
}
