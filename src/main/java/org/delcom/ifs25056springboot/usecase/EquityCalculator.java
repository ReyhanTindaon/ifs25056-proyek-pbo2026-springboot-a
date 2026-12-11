package org.delcom.ifs25056springboot.usecase;

import org.delcom.ifs25056springboot.domain.entity.Contribution;
import org.delcom.ifs25056springboot.domain.entity.ContributionStatus;
import org.delcom.ifs25056springboot.domain.entity.MemberRole;
import org.delcom.ifs25056springboot.domain.entity.RiskWeights;
import org.delcom.ifs25056springboot.domain.entity.VaultMember;
import org.delcom.ifs25056springboot.domain.entity.VaultMemberStatus;

import java.math.BigDecimal;
import java.math.BigInteger;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Allocates an equity pool and its royalty share from weighted member contributions. */
public final class EquityCalculator {
    private static final BigDecimal HUNDRED = new BigDecimal("100");
    private static final BigInteger PERCENT_UNITS = BigInteger.valueOf(10_000);

    public List<Allocation> calculate(List<WeightedMember> members, BigDecimal royaltyPoolPercent,
                                      BigDecimal royaltyRevenue) {
        validate(members, royaltyPoolPercent, royaltyRevenue);
        List<BigDecimal> values = members.stream()
                .map(member -> member.weightedValue().setScale(2, RoundingMode.HALF_UP)).toList();
        BigDecimal total = values.stream().reduce(BigDecimal.ZERO, BigDecimal::add);
        if (total.signum() == 0) {
            return members.stream().map(member -> new Allocation(member.memberId(), BigDecimal.ZERO.setScale(2),
                    BigDecimal.ZERO.setScale(2))).toList();
        }

        List<ShareRemainder> remainders = new ArrayList<>();
        int[] units = new int[members.size()];
        int allocated = 0;
        BigInteger totalUnits = total.movePointRight(2).toBigIntegerExact();
        for (int i = 0; i < members.size(); i++) {
            BigInteger memberUnits = values.get(i).movePointRight(2).toBigIntegerExact();
            BigInteger[] quotientAndRemainder = memberUnits.multiply(PERCENT_UNITS).divideAndRemainder(totalUnits);
            units[i] = quotientAndRemainder[0].intValueExact();
            allocated += units[i];
            remainders.add(new ShareRemainder(i, quotientAndRemainder[1]));
        }
        remainders.sort(Comparator.comparing(ShareRemainder::fraction).reversed()
                .thenComparingInt(ShareRemainder::index));
        for (int i = 0; i < 10_000 - allocated; i++) {
            units[remainders.get(i).index()]++;
        }

        List<Allocation> result = new ArrayList<>();
        for (int i = 0; i < members.size(); i++) {
            BigDecimal sharePercent = BigDecimal.valueOf(units[i], 2);
            BigDecimal royalty = royaltyRevenue.multiply(royaltyPoolPercent).multiply(sharePercent)
                    .divide(new BigDecimal("10000")).setScale(2, RoundingMode.HALF_UP);
            result.add(new Allocation(members.get(i).memberId(), sharePercent, royalty));
        }
        return List.copyOf(result);
    }

    public List<Allocation> calculate(List<VaultMember> members, List<MemberRole> roles,
                                      List<Contribution> contributions, RiskWeights weights,
                                      BigDecimal royaltyPoolPercent, BigDecimal royaltyRevenue) {
        return calculate(members, roles, contributions, weights, royaltyPoolPercent, royaltyRevenue, Map.of());
    }

    public List<Allocation> calculate(List<VaultMember> members, List<MemberRole> roles,
                                      List<Contribution> contributions, RiskWeights weights,
                                      BigDecimal royaltyPoolPercent, BigDecimal royaltyRevenue,
                                      Map<Integer, BigDecimal> hourlyRateOverrides) {
        if (members == null || roles == null || contributions == null || weights == null
                || hourlyRateOverrides == null) {
            throw new IllegalArgumentException("Data kontribusi untuk kalkulator wajib diisi");
        }
        List<WeightedMember> weightedMembers = members.stream().map(member -> {
            if (member == null) {
                throw new IllegalArgumentException("Anggota kalkulator tidak valid");
            }
            if (member.getStatus() == VaultMemberStatus.LEFT) {
                return new WeightedMember(member.getId(), BigDecimal.ZERO.setScale(2));
            }
            MemberRole role = roles.stream().filter(item -> item != null && item.getId() == member.getRoleId())
                    .findFirst().orElseThrow(() -> new IllegalArgumentException("Peran anggota tidak ditemukan"));
            BigDecimal hourlyRate = hourlyRateOverrides.getOrDefault(role.getId(), role.getHourlyRate());
            if (hourlyRate == null || hourlyRate.signum() < 0) {
                throw new IllegalArgumentException("Tarif peran tidak valid");
            }
            BigDecimal total = BigDecimal.ZERO;
            for (Contribution contribution : contributions) {
                if (contribution == null) {
                    throw new IllegalArgumentException("Kontribusi kalkulator tidak valid");
                }
                if (contribution.getMemberId() != member.getId()
                        || contribution.getStatus() != ContributionStatus.VERIFIED) {
                    continue;
                }
                BigDecimal value = switch (contribution.getType()) {
                    case HOURS -> contribution.getHours().multiply(hourlyRate).multiply(weights.getHours());
                    case CAPITAL -> contribution.getAmount().multiply(weights.getCapital());
                    case IP -> contribution.getAmount().multiply(weights.getIp());
                };
                total = total.add(value);
            }
            return new WeightedMember(member.getId(), total.setScale(2, RoundingMode.HALF_UP));
        }).toList();
        return calculate(weightedMembers, royaltyPoolPercent, royaltyRevenue);
    }

    private static void validate(List<WeightedMember> members, BigDecimal poolPercent, BigDecimal revenue) {
        if (members == null || poolPercent == null || revenue == null) {
            throw new IllegalArgumentException("Data kalkulator wajib diisi");
        }
        if (poolPercent.signum() < 0 || poolPercent.compareTo(HUNDRED) > 0) {
            throw new IllegalArgumentException("Persentase pool royalti harus antara 0 dan 100");
        }
        if (revenue.signum() < 0) {
            throw new IllegalArgumentException("Pendapatan royalti tidak boleh negatif");
        }
        Set<Integer> ids = new HashSet<>();
        for (WeightedMember member : members) {
            if (member == null || member.weightedValue() == null || member.memberId() <= 0
                    || member.weightedValue().signum() < 0 || !ids.add(member.memberId())) {
                throw new IllegalArgumentException("Nilai anggota kalkulator tidak valid");
            }
        }
    }

    public record WeightedMember(int memberId, BigDecimal weightedValue) { }

    public record Allocation(int memberId, BigDecimal sharePercent, BigDecimal royalty) { }

    private record ShareRemainder(int index, BigInteger fraction) { }
}
