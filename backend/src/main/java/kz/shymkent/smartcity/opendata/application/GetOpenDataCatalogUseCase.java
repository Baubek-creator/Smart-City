package kz.shymkent.smartcity.opendata.application;

import kz.shymkent.smartcity.opendata.infrastructure.DatasetRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@Transactional(readOnly = true)
public class GetOpenDataCatalogUseCase {

    private final DatasetRepository datasetRepository;

    public GetOpenDataCatalogUseCase(DatasetRepository datasetRepository) {
        this.datasetRepository = datasetRepository;
    }

    public List<DatasetSummary> list() {
        return datasetRepository.findAllByOrderByTitleAsc().stream().map(DatasetSummary::from).toList();
    }
}
