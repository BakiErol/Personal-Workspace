# ADR 001: Hexagonal Mimari ve Durum Izolasyonu

## Karar
- Tum is kurallari ve durum makineleri (CalculatorSession) UI bagimsiz workspace-core modulunde tutulur.
- CalculatorDisplayState hem bicimli metin hem de ham BigDecimal degerini tasir.
