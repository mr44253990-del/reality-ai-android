"""In-memory reconstruction job store.

This is a job queue, not a reconstruction engine: photogrammetry needs a
cloud GPU worker that is not provisioned. Jobs stay QUEUED and any attempt
to actually run one returns 501 with that explanation.
"""

import threading
import time
import uuid
from typing import Optional

from pydantic import BaseModel, Field


class ReconstructionJob(BaseModel):
    job_id: str
    name: str
    image_count: int
    status: str = "QUEUED"
    created_at: float
    message: str = (
        "Queued. Photogrammetry reconstruction needs a cloud GPU worker, "
        "which is not provisioned yet — no mesh will be produced."
    )


class CreateJobRequest(BaseModel):
    name: str = "Untitled reconstruction"
    image_count: int = Field(default=0, ge=0)


class JobStore:
    def __init__(self) -> None:
        self._jobs: dict[str, ReconstructionJob] = {}
        self._lock = threading.Lock()

    def create(self, request: CreateJobRequest) -> ReconstructionJob:
        job = ReconstructionJob(
            job_id=str(uuid.uuid4()),
            name=request.name,
            image_count=request.image_count,
            created_at=time.time(),
        )
        with self._lock:
            self._jobs[job.job_id] = job
        return job

    def get(self, job_id: str) -> Optional[ReconstructionJob]:
        with self._lock:
            return self._jobs.get(job_id)


STORE = JobStore()
